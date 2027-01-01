package com.myway.angular.sandbox.services.task.dto.dsl

import JobStatus.{JobRunning, JobScheduled}
import io.circe.{Decoder, Encoder, Json}
import io.circe.syntax.*

import java.time.Instant
import java.util.UUID
import scala.util.Try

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
  val createdAt: Instant
  val status: JobStatus
  val functionalId: String

object JobDto:
  given Encoder[Instant] = Encoder.encodeString.contramap(_.toString)
  given Decoder[Instant] = Decoder.decodeString.emapTry(value => Try(Instant.parse(value)))

  given Encoder[JobDto] = Encoder.instance { job =>
    Json.obj(
      "id"           -> job.id.asJson,
      "status"       -> job.status.asJson,
      "createdAt"    -> job.createdAt.asJson,
      "functionalId" -> job.functionalId.asJson
    )
  }

case class ScheduledDto(
  override val id: UUID,
  override val createdAt: Instant,
  override val status: JobStatus = JobScheduled,
  override val functionalId: String = ""
) extends JobDto

case class RunningDto(
  override val id: UUID,
  override val createdAt: Instant,
  override val status: JobStatus = JobRunning,
  override val functionalId: String = ""
) extends JobDto

case class CompletedDto(
  override val id: UUID,
  override val createdAt: Instant,
  override val status: JobStatus,
  override val functionalId: String = ""
) extends JobDto
