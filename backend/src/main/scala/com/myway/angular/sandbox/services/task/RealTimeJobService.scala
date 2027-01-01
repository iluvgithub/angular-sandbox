package com.myway.angular.sandbox.services.task

import cats.Monad
import com.myway.angular.sandbox.services.task.dto.dsl.{JobDisplayer, JobDto}
import com.myway.angular.sandbox.services.task.engine.dsl.Job
import fs2.Stream

trait RealTimeJobService[F[_]]:
  def jobs: Stream[F, JobDto]

object RealTimeJobServiceInstance:
  def apply[F[_]: Monad](
    jobStream: Stream[F, Job[F]],
    jobDisplayer: JobDisplayer[F]
  ): RealTimeJobService[F] =
    new RealTimeJobService[F]:
      override val jobs: Stream[F, JobDto] = jobStream.map(jobDisplayer.convert)
