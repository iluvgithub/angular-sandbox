package com.myway.angular.sandbox.services.task.engine.program

import cats.effect.Ref
import cats.effect.kernel.Concurrent
import cats.syntax.all.*
import com.myway.angular.sandbox.services.task.engine.dsl.*
import fs2.Pipe

object JobRunnerProgram:

  def apply[F[_]](
    jobFactory: JobFactory[F],
    refStateJob: Ref[F, StateJob[F]],
    parallelism: Int = 16
  )(using F: Concurrent[F]): JobRunner[F] =
    new JobRunner[F]:

      override def schedule[A](onSchedule: Scheduled[F] => F[Unit])(
        fa: F[A],
        functionalId: String
      ): F[Scheduled[F]] =
        for
          scheduled <- jobFactory.create(fa, functionalId)
          _         <- refStateJob.flatModify(_.enqueue(scheduled)) >> onSchedule(scheduled)
        yield scheduled

      override def process(
        onRunning: Running[F] => F[Unit],
        onCompleted: Completed[F] => F[Unit]
      ): Pipe[F, Unit, Unit] =
        def run(scheduled: Scheduled[F]): F[Unit] =
          for
            running   <- jobFactory.start(scheduled)
            _         <- refStateJob.flatModify(_.addRunning(running)) >> onRunning(running)
            completed <- jobFactory.await(running)
            _         <- refStateJob.flatModify(_.complete(completed)) >> onCompleted(completed)
          yield ()
        _.parEvalMap(parallelism) { _ =>
          for
            optScheduled <- refStateJob.flatModify(_.dequeue)
            _            <- optScheduled.traverse_(run)
          yield ()
        }
