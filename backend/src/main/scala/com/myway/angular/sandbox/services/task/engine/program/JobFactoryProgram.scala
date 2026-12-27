package com.myway.angular.sandbox.services.task.engine.program

import cats.Monad
import cats.effect.kernel.GenConcurrent
import cats.effect.{Deferred, Outcome}
import cats.syntax.all.*
import com.myway.angular.sandbox.services.task.engine.dsl.*

import java.util.UUID

object JobFactoryProgram:

  def apply[F[_]: Monad](taskStarter: TaskStarter[F])(implicit
    F: GenConcurrent[F, ?]
  ): JobFactory[F] =
    new JobFactory[F]:

      override def create[A](task: F[A]): F[Scheduled[F]] =
        for id <- summon[Monad[F]].pure(JobId(UUID.randomUUID()))
        yield Scheduled(id, task.map(_ => ()))

      override def start(scheduled: Scheduled[F]): F[Running[F]] =
        for
          exitCase <- Deferred[F, Outcome[F, Throwable, Unit]]
          fiber <- taskStarter.start(
            scheduled.task, //
            outcome => exitCase.complete(outcome).map(_ => ())
          )
        yield Running(scheduled.id, fiber, exitCase)

      override def await(running: Running[F]): F[Completed[F]] =
        running.exitCase.get.map(exitCase => Completed(running.id, exitCase))

      override def cancel(running: Running[F]): F[Unit] =
        running.fiber.cancel
