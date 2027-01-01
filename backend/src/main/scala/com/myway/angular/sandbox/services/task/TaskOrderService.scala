package com.myway.angular.sandbox.services.task

import fs2.concurrent.Topic
import cats.effect.{Concurrent, IO}
import cats.syntax.all.*
import com.myway.angular.sandbox.services.task.dto.TaskOrderRequest
import com.myway.angular.sandbox.services.task.dto.dsl.{JobDisplayer, JobDto}
import com.myway.angular.sandbox.services.task.engine.dsl.Scheduled
import io.circe.generic.auto.*
import io.circe.syntax.*
import org.http4s.*
import org.http4s.circe.*
import org.http4s.dsl.Http4sDsl

trait TaskOrderService[F[_]]:
  def respond(req: Request[F]): F[Response[F]]

  def buildTopics: F[Map[String, Topic[F, String]]]

object TaskOrderServiceInstance {
  implicit def taskOrderRequestDecoder[F[_]: Concurrent]: EntityDecoder[F, TaskOrderRequest] =
    jsonOf[F, TaskOrderRequest]

  def apply[F[_]: Concurrent](
    scheduler: (F[Unit], String) => F[Scheduled[F]],
    jobDisplayer: JobDisplayer[F],
    taskFactory: TaskOrderRequest => F[Unit]
  ): TaskOrderService[F] =
    new TaskOrderService[F]:
      override def buildTopics: F[Map[String, Topic[F, String]]] =
        Concurrent[F].pure(Map.empty)

      override def respond(req: Request[F]): F[Response[F]] =
        val dsl = Http4sDsl[F]
        import dsl.*

        for
          taskOrderRequest <- req.as[TaskOrderRequest]
          scheduled <- scheduler(taskFactory(taskOrderRequest), taskOrderRequest.taskDescription)
          response  <- Ok(jobDisplayer.convert(scheduled).asJson)
        yield response
}
