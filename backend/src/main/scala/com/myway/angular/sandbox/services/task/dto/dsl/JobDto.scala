package com.myway.angular.sandbox.services.task.dto.dsl

import JobStatus.{JobRunning, JobScheduled}
import io.circe.{Decoder, Encoder, Json}
import io.circe.syntax.*

import java.util.UUID

enum JobStatus(val status: String):
  case JobScheduled extends JobStatus("Scheduled")
  case JobRunning   extends JobStatus("Running")
  case JobFinished  extends JobStatus("Finished")
  case JobError     extends JobStatus("Error")
  case JobCancelled extends JobStatus("Cancelled")

object JobStatus:
  given Encoder[JobStatus] = Encoder.encodeString.contramap(_.status)
  given Decoder[JobStatus] = Decoder.decodeString.emap { status =>
    values.find(_.status == status).toRight(s"Unknown job status: $status")
  }

sealed trait JobDto:
  val id: UUID
  val status: JobStatus

object JobDto:
  given Encoder[JobDto] = Encoder.instance { job =>
    Json.obj(
      "id"     -> job.id.asJson,
      "status" -> job.status.asJson
    )
  }

case class ScheduledDto(override val id: UUID, override val status: JobStatus = JobScheduled)
    extends JobDto

case class RunningDto(override val id: UUID, override val status: JobStatus = JobRunning)
    extends JobDto

case class CompletedDto(override val id: UUID, override val status: JobStatus) extends JobDto
