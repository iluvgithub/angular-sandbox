package com.myway.angular.sandbox.services.task.engine.dsl

import cats.effect.{Deferred, Fiber, Outcome}

import java.util.UUID

case class JobId(value: UUID) extends AnyVal

sealed trait Job[F[_]]
case class Scheduled[F[_]](id: JobId, task: F[Unit]) extends Job[F]
case class Running[F[_]](
  id: JobId,
  fiber: Fiber[F, Throwable, Unit],
  exitCase: Deferred[F, Outcome[F, Throwable, Unit]]
) extends Job[F]
case class Completed[F[_]](id: JobId, exitCase: Outcome[F, Throwable, Unit]) extends Job[F]

trait TaskStarter[F[_]]:
  def start(
    fa: F[Unit],
    finalizer: Outcome[F, Throwable, Unit] => F[Unit]
  ): F[Fiber[F, Throwable, Unit]]

trait JobFactory[F[_]]:

  def create[A](task: F[A]): F[Scheduled[F]]

  def start(scheduled: Scheduled[F]): F[Running[F]]

  def await(running: Running[F]): F[Completed[F]]

  def cancel(running: Running[F]): F[Unit]

trait StateJob[F[_]]:
  def enqueue(job: Scheduled[F]): StateJob[F]
  def dequeue: (StateJob[F], Option[Scheduled[F]])
  def addRunning(job: Running[F]): StateJob[F]
  def removeRunning(job: JobId): (StateJob[F], Option[Running[F]])
  def complete(job: Completed[F]): StateJob[F]
