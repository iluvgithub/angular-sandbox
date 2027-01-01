package com.myway.angular.sandbox.services.task.engine.dsl
import fs2.{Pipe, Stream}
trait JobRunner[F[_]]:

  def schedule[A](onSchedule: Scheduled[F] => F[Unit])(
    fa: F[A],
    functionalId: String = ""
  ): F[Scheduled[F]]

  def process(
    onRunning: Running[F] => F[Unit],
    onCompleted: Completed[F] => F[Unit]
  ): Pipe[F, Unit, Unit]
