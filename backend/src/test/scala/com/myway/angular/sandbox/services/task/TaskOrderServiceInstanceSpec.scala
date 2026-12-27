package com.myway.angular.sandbox.services.task

import cats.effect.IO
import com.myway.angular.sandbox.services.task.TaskOrderServiceInstance._
import io.circe.generic.auto._
import munit.CatsEffectSuite
import org.http4s._
import org.http4s.circe.CirceEntityCodec._
import org.http4s.implicits._
import org.scalatest.matchers.should.Matchers

class TaskOrderServiceInstanceSpec extends CatsEffectSuite with Matchers {

  test("respond decodes a JSON task order and returns an accepted response") {
    val request = Request[IO](Method.POST, uri"/api/tasksubmit")
      .withEntity(TaskOrderRequest("Prepare the release"))

    for {
      response <- TaskOrderServiceInstance.respond(request)
      body     <- response.as[TaskOrderResponse]
    } yield {
      response.status shouldBe Status.Ok
      response.contentType.map(_.mediaType) shouldBe Some(
        MediaType.application.json
      )
      body shouldBe TaskOrderResponse("accepted")
    }
  }
}
