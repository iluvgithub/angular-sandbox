package com.myway.angular.sandbox.services.task.engine.program

import cats.Monad
import cats.effect.kernel.{GenConcurrent, MonadCancel}
import cats.effect.{Clock, Deferred, Outcome, Ref}
import cats.syntax.all.*
import com.myway.angular.sandbox.services.task.engine.dsl.*

import java.util.UUID

object JobFactoryProgram:

  def apply[F[_]: Monad](taskStarter: TaskStarter[F], clock: Clock[F])(using
    F: GenConcurrent[F, ?]
  ): JobFactory[F] =
    new JobFactory[F]:

      override def create[A](task: F[A], functionalId: String): F[Scheduled[F]] =
        for
          id        <- summon[Monad[F]].pure(JobId(UUID.randomUUID()))
          createdAt <- clock.realTimeInstant
        yield Scheduled(id, functionalId, createdAt, task.map(_ => ()))

      override def start(scheduled: Scheduled[F]): F[Running[F]] =
        for
          deferredOut <- Deferred[F, Outcome[F, Throwable, Unit]]
          fiber <- taskStarter.start(
            scheduled.task, //
            out => deferredOut.complete(out).map(_ => ())
          )
        yield Running(scheduled.id, scheduled.functionalId, scheduled.createdAt, fiber, deferredOut)

      override def await(running: Running[F]): F[Completed[F]] =
        running.deferredOutcome.get.map(outcome =>
          Completed(running.id, running.functionalId, running.createdAt, outcome)
        )

      override def cancel(running: Running[F]): F[Completed[F]] =
        for _ <- running.fiber.cancel
        yield Completed(running.id, running.functionalId, running.createdAt, Outcome.Canceled())

  def decorate[F[_]](jobFactory: JobFactory[F], ref: Ref[F, StateJob[F]])(using
    F: MonadCancel[F, Throwable]
  ): JobFactory[F] =
    new JobFactory[F]:

      private def guard(isSuccess: Boolean): String => F[Unit] = msg =>
        for _ <-
            if (isSuccess) F.pure(())
            else F.raiseError[Unit](new RuntimeException())
        yield ()

      override def create[A](task: F[A], functionalId: String): F[Scheduled[F]] =
        for
          sch <- jobFactory.create(task, functionalId)
          _   <- ref.flatModify(_.enqueue(sch))
          _   <- F.pure(s"cannot create job:${sch.id}")
        yield sch

      override def start(scheduled: Scheduled[F]): F[Running[F]] =
        for
          run <- jobFactory.start(scheduled)
          e   <- ref.flatModify(_.addRunning(run)).attempt
          _   <- guard(e.isRight)(s"cannot start job:${scheduled.id}")
        yield run

      override def await(running: Running[F]): F[Completed[F]] =
        for
          completed <- jobFactory.await(running)
          _         <- registerRunningToComplete(running, completed)
          _         <- F.pure(s"no more waiting job:${running.id}")
        yield completed

      private def registerRunningToComplete(
        running: Running[F],
        completed: Completed[F]
      ): F[Unit] = ref.flatModify(_.complete(completed)).map(_.isDefined)

      override def cancel(running: Running[F]): F[Completed[F]] =
        for
          completed <- jobFactory.cancel(running)
          _         <- registerRunningToComplete(running, completed)
          _         <- F.pure(s"cancel job:${running.id}")
        yield completed
