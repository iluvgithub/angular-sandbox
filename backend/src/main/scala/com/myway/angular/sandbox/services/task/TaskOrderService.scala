package com.myway.angular.sandbox.services.task

import cats.effect.{Concurrent, Ref}
import cats.syntax.all.*
import com.myway.angular.sandbox.services.task.dto.TaskOrderRequest
import com.myway.angular.sandbox.services.task.dto.dsl.JobDto
import com.myway.angular.sandbox.services.task.dto.program.JobDisplayerProgram
import com.myway.angular.sandbox.services.task.engine.dsl.{JobFactory, StateJob}
import io.circe.generic.auto.*
import io.circe.syntax.*
import org.http4s.*
import org.http4s.circe.*
import org.http4s.dsl.Http4sDsl

trait TaskOrderService[F[_]]:
  def respond(req: Request[F]): F[Response[F]]

object TaskOrderServiceInstance {
  implicit def taskOrderRequestDecoder[F[_]: Concurrent]: EntityDecoder[F, TaskOrderRequest] =
    jsonOf[F, TaskOrderRequest]

  def apply[F[_]: Concurrent](
    jobFactory: JobFactory[F],
    refStateJob: Ref[F, StateJob[F]],
    taskFactory: TaskOrderRequest => F[Unit]
  ): TaskOrderService[F] =
    new TaskOrderService[F]:
      private val jobDisplayer = JobDisplayerProgram[F]

      override def respond(req: Request[F]): F[Response[F]] =
        val dsl = Http4sDsl[F]
        import dsl.*

        for
          taskOrderRequest <- req.as[TaskOrderRequest]
          scheduled        <- jobFactory.create(taskFactory(taskOrderRequest))
          _                <- refStateJob.flatModify(_.enqueue(scheduled))
          response         <- Ok(jobDisplayer.convert(scheduled).asJson)
        yield response
}
