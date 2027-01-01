package com.myway.angular.sandbox.services.task.engine.dsl

import cats.effect.{Deferred, Fiber, Outcome}

import java.time.Instant
import java.util.UUID

case class JobId(uuid: UUID) extends AnyVal

sealed trait Job[F[_]]:
  val id: JobId
  val functionalId: String
  val createdAt: Instant

case class Scheduled[F[_]](
  override val id: JobId,
  override val functionalId: String,
  override val createdAt: Instant,
  task: F[Unit]
) extends Job[F]
case class Running[F[_]](
  override val id: JobId,
  override val functionalId: String,
  override val createdAt: Instant,
  fiber: Fiber[F, Throwable, Unit],
  deferredOutcome: Deferred[F, Outcome[F, Throwable, Unit]]
) extends Job[F]
case class Completed[F[_]](
  override val id: JobId,
  override val functionalId: String,
  override val createdAt: Instant,
  outcome: Outcome[F, Throwable, Unit]
) extends Job[F]
