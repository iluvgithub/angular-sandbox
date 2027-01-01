package com.myway.angular.sandbox.services.task

import cats.effect.{Concurrent, Ref}
import cats.syntax.all._
import com.myway.angular.sandbox.services.task.dto.dsl.JobDto
import com.myway.angular.sandbox.services.task.dto.program.JobDisplayerProgram
import com.myway.angular.sandbox.services.task.engine.dsl.{JobFactory, StateJob}
import com.myway.angular.sandbox.services.task.dto.TaskOrderRequest
import io.circe.generic.auto._
import io.circe.syntax._
import org.http4s._
import org.http4s.circe._
import org.http4s.dsl.Http4sDsl

trait TaskOrderService[F[_]]:
  def respond(req: Request[F]): F[Response[F]]

object TaskOrderServiceInstance {
  implicit def taskOrderRequestDecoder[F[_]: Concurrent]: EntityDecoder[F, TaskOrderRequest] =
    jsonOf[F, TaskOrderRequest]

  def apply[F[_]: Concurrent](
    jobFactory: JobFactory[F],
    refStateJob: Ref[F, StateJob[F]]
  ): TaskOrderService[F] =
    new TaskOrderService[F]:
      private val jobDisplayer = JobDisplayerProgram[F]

      override def respond(req: Request[F]): F[Response[F]] =
        val dsl = Http4sDsl[F]
        import dsl._

        req.as[TaskOrderRequest].flatMap { _ =>
          jobFactory.create(Concurrent[F].unit).flatMap { scheduled =>
            refStateJob.flatModify(_.enqueue(scheduled)) >>
              Ok(jobDisplayer.convert(scheduled).asJson)
          }
        }
}
