package com.myway.angular.sandbox.services.task.engine.dsl

trait JobFactory[F[_]]:

  def create[A](task: F[A], functionalId: String): F[Scheduled[F]]

  def start(scheduled: Scheduled[F]): F[Running[F]]

  def await(running: Running[F]): F[Completed[F]]

  def cancel(running: Running[F]): F[Completed[F]]
