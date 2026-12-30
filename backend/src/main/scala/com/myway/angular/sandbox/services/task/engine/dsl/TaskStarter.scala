package com.myway.angular.sandbox.services.task.engine.dsl

import cats.effect.{Fiber, Outcome}

trait TaskStarter[F[_]]:
  def start(
    fa: F[Unit],
    finalizer: Outcome[F, Throwable, Unit] => F[Unit]
  ): F[Fiber[F, Throwable, Unit]]
