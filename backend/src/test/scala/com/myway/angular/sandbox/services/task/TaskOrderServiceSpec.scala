package com.myway.angular.sandbox.services.task

import cats.effect.{IO, Ref}
import com.myway.angular.sandbox.services.task.dto.TaskOrderRequest
import com.myway.angular.sandbox.services.task.dto.dsl.ScheduledDto
import com.myway.angular.sandbox.services.task.dto.program.JobDisplayerProgram
import com.myway.angular.sandbox.services.task.engine.interpreter.IoTaskStarter
import com.myway.angular.sandbox.services.task.engine.program.{JobFactoryProgram, MemoryStateJobProgram}
import com.myway.angular.sandbox.services.task.engine.dsl.StateJob
import io.circe.generic.auto._
import munit.CatsEffectSuite
import org.http4s._
import org.http4s.circe.CirceEntityCodec._
import org.http4s.implicits._
import org.scalatest.matchers.should.Matchers

class TaskOrderServiceSpec extends CatsEffectSuite with Matchers:

  test("respond decodes a JSON task order and returns the scheduled job DTO") {
    val request = Request[IO](Method.POST, uri"/api/tasksubmit")
      .withEntity(TaskOrderRequest("Prepare the release"))

    for
      state <- Ref.of[IO, StateJob[IO]](MemoryStateJobProgram[IO]())
      service = TaskOrderServiceInstance(
        JobFactoryProgram(IoTaskStarter),
        state,
        JobDisplayerProgram[IO],
        _ => IO.unit
      )
      response <- service.respond(request)
      body     <- response.as[ScheduledDto]
    yield {
      response.status shouldBe Status.Ok
      response.contentType.map(_.mediaType) shouldBe Some(
        MediaType.application.json
      )
      body.id should not be null
      body.status.status shouldBe "Scheduled"
    }
  }
