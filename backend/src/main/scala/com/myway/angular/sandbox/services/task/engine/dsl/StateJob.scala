package com.myway.angular.sandbox.services.task.engine.dsl

trait StateJob[F[_]]:
  def enqueue(job: Scheduled[F]): StateJob[F]
  def dequeue: (StateJob[F], Option[Scheduled[F]])
  def addRunning(job: Running[F]): StateJob[F]
  def removeRunning(job: JobId): (StateJob[F], Option[Running[F]])
  def complete(job: Completed[F]): StateJob[F]
