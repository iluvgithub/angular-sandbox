package com.myway.angular.sandbox.services.task.engine.program
import cats.MonadError
import cats.data.Chain
import com.myway.angular.sandbox.services.task.engine.dsl.*

case class MemoryStateJobProgram[F[_]: [G[_]] =>> MonadError[G, Throwable]](
  scheduledJobs: Chain[Scheduled[F]] = Chain.empty[Scheduled[F]],
  runningJobs: Map[JobId, Running[F]] = Map.empty[JobId, Running[F]],
  completedJobs: Chain[Completed[F]] = Chain.empty[Completed[F]]
) extends StateJob[F]:

  override def snapshot: List[Job[F]] =
    scheduledJobs.toList ++ runningJobs.values.toList ++ completedJobs.toList

  override def enqueue(job: Scheduled[F]): (StateJob[F], F[Unit]) =
    (this.copy(scheduledJobs = scheduledJobs :+ job), MonadError[F, Throwable].pure(()))

  override def dequeue: (StateJob[F], F[Option[Scheduled[F]]]) =
    scheduledJobs.uncons match {
      case Some((head, tail)) =>
        copy(scheduledJobs = tail) -> MonadError[F, Throwable].pure(Some(head))
      case None => this -> MonadError[F, Throwable].pure(None)
    }

  override def addRunning(job: Running[F]): (StateJob[F], F[Unit]) =
    if (runningJobs.contains(job.id))
      this -> raiseError(s"Already running:${job.id}")
    else
      this.copy(runningJobs = runningJobs + (job.id -> job)) -> MonadError[F, Throwable]
        .pure(())

  override def complete(job: Completed[F]): (StateJob[F], F[Option[Running[F]]]) =
    runningJobs.get(job.id) match {
      case None =>
        this -> raiseError(s"No running:${job.id} ")
      case Some(r) =>
        this.copy(
          runningJobs = runningJobs - job.id,
          completedJobs = completedJobs :+ job
        ) -> MonadError[F, Throwable].pure(Some(r))
    }

  private def raiseError[A](message: String): F[A] =
    MonadError[F, Throwable].raiseError(new RuntimeException(message))
