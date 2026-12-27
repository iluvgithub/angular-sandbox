package com.myway.angular.sandbox.services.task.engine.interpreter

import cats.effect.{Deferred, IO, Outcome}
import cats.syntax.all.*
import com.myway.angular.sandbox.services.task.engine.dsl.{Completed, JobFactory, JobId, Running, Scheduled}

import java.util.UUID

object IoJobFactory extends JobFactory[IO]:

  override def create[A](task: IO[A]): IO[Scheduled[IO]] =
    for id <- IO.delay(JobId(UUID.randomUUID()))
    yield Scheduled(id, task.void)

  override def start(scheduled: Scheduled[IO]): IO[Running[IO]] =
    for
      exitCase <- Deferred[IO, Outcome[IO, Throwable, Unit]]
      fiber <- scheduled.task
        .guaranteeCase(outcome => exitCase.complete(outcome).void)
        .start
    yield Running(scheduled.id, fiber, exitCase)

  override def await(running: Running[IO]): IO[Completed[IO]] =
    running.exitCase.get.map(exitCase => Completed(running.id, exitCase))

  override def cancel(running: Running[IO]): IO[Unit] =
    running.fiber.cancel
