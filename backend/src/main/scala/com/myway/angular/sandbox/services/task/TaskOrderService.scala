package com.myway.angular.sandbox.services.task

import cats.effect.Concurrent
import cats.syntax.all._
import io.circe.generic.auto._
import io.circe.syntax._
import org.http4s._
import org.http4s.circe._
import org.http4s.dsl.Http4sDsl

trait TaskOrderService {
  def respond[F[_]: Concurrent](req: Request[F]): F[Response[F]]
}

object TaskOrderServiceInstance extends TaskOrderService {
  final case class TaskOrderRequest(taskDescription: String)
  final case class TaskOrderResponse(status: String)

  implicit def taskOrderRequestDecoder[F[_]: Concurrent]
      : EntityDecoder[F, TaskOrderRequest] =
    jsonOf[F, TaskOrderRequest]

  override def respond[F[_]: Concurrent](req: Request[F]): F[Response[F]] = {
    val dsl = Http4sDsl[F]
    import dsl._

    req.as[TaskOrderRequest].flatMap { _ =>
      Ok(TaskOrderResponse("accepted").asJson)
    }
  }
}
