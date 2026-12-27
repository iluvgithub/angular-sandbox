package com.myway.angular.sandbox.services.task.engine.program
import cats.data.Chain
import com.myway.angular.sandbox.services.task.engine.dsl.*

case class MemoryStateJobProgram[F[_]](
  maxRunningJobs: Int,
  scheduledJobs: Chain[Scheduled[F]],
  runningJobs: Map[JobId, Running[F]],
  completedJobs: Chain[Completed[F]]
) extends StateJob[F]:

  override def enqueue(job: Scheduled[F]): StateJob[F] =
    this.copy(scheduledJobs = scheduledJobs :+ job)

  override def dequeue: (StateJob[F], Option[Scheduled[F]]) =
    if (runningJobs.size >= maxRunningJobs)
      this -> None
    else
      scheduledJobs.uncons match {
        case Some((head, tail)) => copy(scheduledJobs = tail) -> Some(head)
        case None               => this                       -> None
      }

  override def addRunning(job: Running[F]): StateJob[F] =
    // check is an already running job exists
    this.copy(runningJobs = runningJobs - job.id + (job.id -> job))

  override def removeRunning(jobId: JobId): (StateJob[F], Option[Running[F]]) =
    runningJobs.get(jobId) match {
      case None    => (this, None)
      case Some(r) => (this.copy(runningJobs = runningJobs - jobId), Some(r))
    }

  override def complete(job: Completed[F]): StateJob[F] =
    this.copy(completedJobs = completedJobs :+ job)
