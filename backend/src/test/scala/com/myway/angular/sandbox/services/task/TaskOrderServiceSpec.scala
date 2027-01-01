package com.myway.angular.sandbox.services.task

import cats.effect.IO
import com.myway.angular.sandbox.services.task.dto.TaskOrderRequest
import com.myway.angular.sandbox.services.task.dto.dsl.ScheduledDto
import com.myway.angular.sandbox.services.task.dto.program.JobDisplayerProgram
import com.myway.angular.sandbox.services.task.engine.dsl.{JobId, Scheduled}
import io.circe.generic.auto.*
import munit.CatsEffectSuite
import org.http4s.*
import org.http4s.circe.CirceEntityCodec.*
import org.http4s.implicits.*
import org.scalatest.matchers.should.Matchers

import java.time.Instant
import java.util.UUID

class TaskOrderServiceSpec extends CatsEffectSuite with Matchers:

  test("respond decodes a JSON task order and returns the scheduled job DTO") {
    val request = Request[IO](Method.POST, uri"/api/tasksubmit")
      .withEntity(TaskOrderRequest("Prepare the release"))
    val uuid: UUID = UUID.randomUUID()
    val scheduler: (IO[Unit], String) => IO[Scheduled[IO]] =
      (io, funId) => IO(Scheduled(JobId(uuid), funId, Instant.EPOCH, io))
    val service = TaskOrderServiceInstance(
      scheduler,
      JobDisplayerProgram[IO],
      _ => IO.unit
    )
    for
      response <- service.respond(request)
      body     <- response.as[ScheduledDto]
    yield {
      response.status shouldBe Status.Ok
      response.contentType.map(_.mediaType) shouldBe Some(
        MediaType.application.json
      )
      body.id shouldBe uuid
      body.status.status shouldBe "Scheduled"
    }
  }
