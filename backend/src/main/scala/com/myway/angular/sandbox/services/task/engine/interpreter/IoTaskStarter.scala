package com.myway.angular.sandbox.services.task.engine.interpreter

import cats.effect.{Deferred, Fiber, IO, Outcome}
import com.myway.angular.sandbox.services.task.engine.dsl.TaskStarter

object IoTaskStarter extends TaskStarter[IO]:

  override def start(
    fa: IO[Unit],
    finalizer: Outcome[IO, Throwable, Unit] => IO[Unit]
  ): IO[Fiber[IO, Throwable, Unit]] =
    fa.guaranteeCase(finalizer).start
