package com.myway.angular.sandbox.services.task.engine.dsl

trait StateJob[F[_]]:
  def snapshot: List[Job[F]]

  def enqueue(job: Scheduled[F]): (StateJob[F], F[Unit])
  def dequeue: (StateJob[F], F[Option[Scheduled[F]]])

  def addRunning(job: Running[F]): (StateJob[F], F[Unit])
  def complete(job: Completed[F]): (StateJob[F], F[Option[Running[F]]])
