package com.myway.angular.sandbox.services.task.dto.program

import cats.Monad
import cats.effect.Outcome
import com.myway.angular.sandbox.services.task.dto.dsl.*
import com.myway.angular.sandbox.services.task.engine.dsl.*

object JobDisplayerProgram:

  def apply[F[_]: Monad]: JobDisplayer[F] =
    new JobDisplayer[F]:
      override def convert(job: Job[F]): JobDto =
        job match
          case Scheduled(id, createdAt, _)  => ScheduledDto(id.uuid, createdAt)
          case Running(id, createdAt, _, _) => RunningDto(id.uuid, createdAt)
          case Completed(id, createdAt, outcome) =>
            val completionStatus: JobStatus = outcome match
              case Outcome.Succeeded(_) => JobStatus.JobFinished
              case Outcome.Errored(_)   => JobStatus.JobError
              case Outcome.Canceled()   => JobStatus.JobCancelled
            CompletedDto(id.uuid, createdAt, completionStatus)
