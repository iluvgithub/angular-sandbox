package com.myway.angular.sandbox.services.task.dto.program

import cats.effect.{IO, Outcome}
import com.myway.angular.sandbox.services.task.dto.dsl.*
import com.myway.angular.sandbox.services.task.engine.dsl.*
import munit.CatsEffectSuite
import org.scalatest.matchers.should.Matchers

import java.util.UUID

class JobDisplayerProgramSpec extends CatsEffectSuite with Matchers:

  private val displayer = JobDisplayerProgram[IO]
  private val id        = JobId(UUID.randomUUID())

  test("converts scheduled and running jobs"):
    val scheduled = Scheduled[IO](id, IO.unit)
    val running   = Running[IO](id, null, null)

    displayer.convert(scheduled) shouldBe ScheduledDto(id.uuid)
    displayer.convert(running) shouldBe RunningDto(id.uuid)

  test("converts completed outcomes to their display statuses"):
    val succeeded = Completed[IO](id, Outcome.Succeeded(IO.unit))
    val errored   = Completed[IO](id, Outcome.Errored(new RuntimeException("failed")))
    val canceled  = Completed[IO](id, Outcome.Canceled())

    displayer.convert(succeeded) shouldBe CompletedDto(id.uuid, JobStatus.JobFinished)
    displayer.convert(errored) shouldBe CompletedDto(id.uuid, JobStatus.JobError)
    displayer.convert(canceled) shouldBe CompletedDto(id.uuid, JobStatus.JobCancelled)
