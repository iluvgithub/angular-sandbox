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
  val functionalId: String
  val createdAt: Instant
  val status: JobStatus

object JobDto:
  given Encoder[Instant] = Encoder.encodeString.contramap(_.toString)
  given Decoder[Instant] = Decoder.decodeString.emapTry(value => Try(Instant.parse(value)))

  given Encoder[JobDto] = Encoder.instance { job =>
    Json.obj(
      "id"           -> job.id.asJson,
      "functionalId" -> job.functionalId.asJson,
      "createdAt"    -> job.createdAt.asJson,
      "status"       -> job.status.asJson
    )
  }

case class ScheduledDto(
  override val id: UUID,
  override val functionalId: String = "",
  override val createdAt: Instant,
  override val status: JobStatus = JobScheduled
) extends JobDto

case class RunningDto(
  override val id: UUID,
  override val functionalId: String = "",
  override val createdAt: Instant,
  override val status: JobStatus = JobRunning
) extends JobDto

case class CompletedDto(
  override val id: UUID,
  override val functionalId: String = "",
  override val createdAt: Instant,
  override val status: JobStatus
) extends JobDto
