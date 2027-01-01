package com.myway.angular.sandbox.services.task.dto.program

import cats.effect.{IO, Outcome}
import com.myway.angular.sandbox.services.task.dto.dsl.*
import com.myway.angular.sandbox.services.task.engine.dsl.*
import munit.CatsEffectSuite
import org.scalatest.matchers.should.Matchers

import java.time.Instant
import java.util.UUID

class JobDisplayerProgramSpec extends CatsEffectSuite with Matchers:

  private val displayer    = JobDisplayerProgram[IO]
  private val id           = JobId(UUID.randomUUID())
  private val functionalId = "order-42"

  test("converts scheduled and running jobs"):
    val scheduled = Scheduled[IO](id, functionalId, Instant.EPOCH, IO.unit)
    val running   = Running[IO](id, functionalId, Instant.EPOCH, null, null)

    displayer.convert(scheduled) shouldBe ScheduledDto(
      id.uuid,
      functionalId,
      Instant.EPOCH
    )
    displayer.convert(running) shouldBe RunningDto(
      id.uuid,
      functionalId,
      Instant.EPOCH
    )

  test("converts completed outcomes to their display statuses"):
    val succeeded = Completed[IO](id, functionalId, Instant.EPOCH, Outcome.Succeeded(IO.unit))
    val errored = Completed[IO](
      id,
      functionalId,
      Instant.EPOCH,
      Outcome.Errored(new RuntimeException("failed"))
    )
    val canceled = Completed[IO](id, functionalId, Instant.EPOCH, Outcome.Canceled())

    displayer.convert(succeeded) shouldBe CompletedDto(
      id.uuid,
      functionalId,
      Instant.EPOCH,
      JobStatus.JobFinished
    )
    displayer.convert(errored) shouldBe CompletedDto(
      id.uuid,
      functionalId,
      Instant.EPOCH,
      JobStatus.JobError
    )
    displayer.convert(canceled) shouldBe CompletedDto(
      id.uuid,
      functionalId,
      Instant.EPOCH,
      JobStatus.JobCancelled
    )
