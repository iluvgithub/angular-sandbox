package com.myway.angular.sandbox.services.task.engine.program

import cats.effect.kernel.Clock
import cats.effect.kernel.Outcome.Succeeded
import cats.effect.testkit.TestControl
import cats.effect.{IO, Ref}
import com.myway.angular.sandbox.services.task.engine.dsl.*
import com.myway.angular.sandbox.services.task.engine.interpreter.IoTaskStarter
import fs2.Stream
import munit.CatsEffectSuite
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchersSugar.any
import org.mockito.MockitoSugar.{mock, verify, when}
import org.scalatest.matchers.should.Matchers

import java.time.Instant
import java.util.UUID
import scala.concurrent.duration.DurationInt

class JobRunnerProgramSpec extends CatsEffectSuite with Matchers:

  val jobId                  = JobId(UUID.randomUUID())
  val stateJob: StateJob[IO] = mock[StateJob[IO]]

  val jobFactory: JobFactory[IO] = mock[JobFactory[IO]]
  val scheduled                  = Scheduled[IO](jobId, "", Instant.EPOCH, IO(()))

  test("schedule enqueues a job which is then scheduled"):
    when(stateJob.enqueue(any())).thenReturn((stateJob, IO(())))
    when(stateJob.dequeue).thenReturn((stateJob, IO(Some(scheduled))))
    when(jobFactory.create(any(), any[String])).thenReturn(IO(scheduled))
    val program =
      for
        stateRef <- Ref.of[IO, StateJob[IO]](stateJob)
        runner = JobRunnerProgram(jobFactory, stateRef, 1)
        scheduledRef <- Ref.of[IO, Int](0)
        scheduledFiber <- runner
          .schedule(_ => IO.sleep(300.millis) >> scheduledRef.update(_ + 1))(IO(()), "")
          .start // fork
        scheduleCount0   <- scheduledRef.get
        _                <- IO.sleep(400.millis)
        scheduleCount1   <- scheduledRef.get
        optScheduled     <- stateRef.get.flatMap(_.dequeue._2)
        outcomeScheduled <- scheduledFiber.join
        scheduledOpt <- outcomeScheduled match {
          case Succeeded(fo) => fo.map(Some(_))
          case _             => IO(None)
        }
      yield
        val enqueuedJob = ArgumentCaptor.forClass(classOf[Scheduled[IO]])
        verify(stateJob).enqueue(enqueuedJob.capture())
        (scheduleCount0, scheduleCount1, optScheduled, enqueuedJob.getValue.id, scheduledOpt)

    TestControl.executeEmbed(program).map {
      case (scheduleCount0, scheduleCount1, optScheduled, enqueuedJobId, scheduledOpt) =>
        scheduleCount0 shouldBe 0
        scheduleCount1 shouldBe 1
        optScheduled.isDefined shouldBe true
        enqueuedJobId shouldBe jobId
        scheduledOpt.isDefined shouldBe true
        scheduledOpt.get.id shouldBe jobId
    }

  test("schedule dequeues a job and process runs it through completion"):
    when(stateJob.dequeue).thenReturn((stateJob, IO(Some(scheduled))))
    val running = Running[IO](jobId, "", Instant.EPOCH, null, null)
    when(jobFactory.start(scheduled)).thenReturn(IO(running))
    when(stateJob.addRunning(running)).thenReturn((stateJob, IO(())))
    val completed = Completed[IO](jobId, "", Instant.EPOCH, null)
    when(jobFactory.await(running)).thenReturn(IO(completed))
    when(stateJob.complete(completed)).thenReturn((stateJob, IO(Some(running))))
    val program = for
      runningRef   <- Ref.of[IO, Int](0)
      completedRef <- Ref.of[IO, Int](0)
      stateRef     <- Ref.of[IO, StateJob[IO]](stateJob)

      runner = JobRunnerProgram(jobFactory, stateRef, 1)
      _ <- runner
        .process(
          _ => runningRef.update(_ + 1),
          _ => completedRef.update(_ + 1)
        )(Stream.emit(()))
        .compile
        .drain
      runningCount  <- runningRef.get
      completeCount <- completedRef.get
    yield
      verify(jobFactory).start(scheduled)
      verify(stateJob).addRunning(running)
      verify(jobFactory).await(running)
      verify(stateJob).complete(completed)
      (runningCount, completeCount)

    TestControl.executeEmbed(program).map { case (runningCount, completeCount) =>
      runningCount shouldBe 1
      completeCount shouldBe 1
    }

  test("schedule dequeues a job and process runs it through completion with real stateJob"):
    val running = Running[IO](jobId, "", Instant.EPOCH, null, null)

    when(stateJob.addRunning(any())).thenReturn((stateJob, IO(())))
    val completed = Completed[IO](jobId, "", Instant.EPOCH, null)
    when(stateJob.complete(any())).thenReturn((stateJob, IO(Some(running))))
    val program = for
      runningRef   <- Ref.of[IO, Int](0)
      completedRef <- Ref.of[IO, Int](0)
      taskRunsRef  <- Ref.of[IO, Int](0)
      _ <- IO(
        when(stateJob.dequeue).thenReturn(
          (
            stateJob,
            IO(Some(Scheduled[IO](jobId, "", Instant.EPOCH, taskRunsRef.update(_ + 1))))
          )
        )
      )
      stateRef <- Ref.of[IO, StateJob[IO]](stateJob)
      jobFactory = JobFactoryProgram(IoTaskStarter, Clock[IO]())
      runner     = JobRunnerProgram(jobFactory, stateRef, 1)
      _ <- runner
        .process(
          _ => runningRef.update(_ + 1),
          _ => completedRef.update(_ + 1)
        )(Stream.emit(()))
        .compile
        .drain
      runningCount  <- runningRef.get
      completeCount <- completedRef.get
      taskRuns      <- taskRunsRef.get
    yield
      verify(stateJob).addRunning(running)
      verify(stateJob).complete(completed)
      (runningCount, completeCount, taskRuns)

    TestControl.executeEmbed(program).map { case (runningCount, completeCount, taskRuns) =>
      runningCount shouldBe 1
      completeCount shouldBe 1
      taskRuns shouldBe 1
    }
