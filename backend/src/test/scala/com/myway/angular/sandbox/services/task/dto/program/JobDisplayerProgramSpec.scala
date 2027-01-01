package com.myway.angular.sandbox.services.task.dto.program

import cats.effect.{IO, Outcome}
import com.myway.angular.sandbox.services.task.dto.dsl.*
import com.myway.angular.sandbox.services.task.engine.dsl.*
import munit.CatsEffectSuite
import org.scalatest.matchers.should.Matchers

import java.time.Instant
import java.util.UUID

class JobDisplayerProgramSpec extends CatsEffectSuite with Matchers:

  private val displayer = JobDisplayerProgram[IO]
  private val id        = JobId(UUID.randomUUID())

  test("converts scheduled and running jobs"):
    val scheduled = Scheduled[IO](id, Instant.EPOCH, IO.unit)
    val running   = Running[IO](id, Instant.EPOCH, null, null)

    displayer.convert(scheduled) shouldBe ScheduledDto(id.uuid, Instant.EPOCH)
    displayer.convert(running) shouldBe RunningDto(id.uuid, Instant.EPOCH)

  test("converts completed outcomes to their display statuses"):
    val succeeded = Completed[IO](id, Instant.EPOCH, Outcome.Succeeded(IO.unit))
    val errored  = Completed[IO](id, Instant.EPOCH, Outcome.Errored(new RuntimeException("failed")))
    val canceled = Completed[IO](id, Instant.EPOCH, Outcome.Canceled())

    displayer
      .convert(succeeded) shouldBe CompletedDto(id.uuid, Instant.EPOCH, JobStatus.JobFinished)
    displayer.convert(errored) shouldBe CompletedDto(id.uuid, Instant.EPOCH, JobStatus.JobError)
    displayer
      .convert(canceled) shouldBe CompletedDto(id.uuid, Instant.EPOCH, JobStatus.JobCancelled)
