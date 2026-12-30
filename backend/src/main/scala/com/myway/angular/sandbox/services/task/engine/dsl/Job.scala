package com.myway.angular.sandbox.services.task.engine.dsl

import cats.effect.{Deferred, Fiber, Outcome}

import java.util.UUID

case class JobId(value: UUID) extends AnyVal

sealed trait Job[F[_]]
case class Scheduled[F[_]](id: JobId, task: F[Unit]) extends Job[F]
case class Running[F[_]](
  id: JobId,
  fiber: Fiber[F, Throwable, Unit],
  deferredOutcome: Deferred[F, Outcome[F, Throwable, Unit]]
) extends Job[F]
case class Completed[F[_]](id: JobId, outcome: Outcome[F, Throwable, Unit]) extends Job[F]
