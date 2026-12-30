package com.myway.angular.sandbox.services.task.engine.dsl

import cats.effect.{Fiber, Outcome}

trait JobFactory[F[_]]:

  def create[A](task: F[A]): F[Scheduled[F]]

  def start(scheduled: Scheduled[F]): F[Running[F]]

  def await(running: Running[F]): F[Completed[F]]

  def cancel(running: Running[F]): F[Completed[F]]
