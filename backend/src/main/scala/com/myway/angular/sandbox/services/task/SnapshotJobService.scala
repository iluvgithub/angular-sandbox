package com.myway.angular.sandbox.services.task

import cats.effect.{IO, Ref}
import cats.syntax.functor.*
import com.myway.angular.sandbox.services.task.dto.dsl.{JobDisplayer, JobDto}
import com.myway.angular.sandbox.services.task.engine.dsl.StateJob

trait SnapshotJobService[F[_]]:
  def snapshot: F[List[JobDto]]

object SnapshotJobServiceInstance:
  def apply(
    refStateJob: Ref[IO, StateJob[IO]],
    jobDisplayer: JobDisplayer[IO]
  ): SnapshotJobService[IO] =
    new SnapshotJobService[IO]:
      override def snapshot: IO[List[JobDto]] =
        refStateJob.get.map(_.snapshot.map(jobDisplayer.convert))
