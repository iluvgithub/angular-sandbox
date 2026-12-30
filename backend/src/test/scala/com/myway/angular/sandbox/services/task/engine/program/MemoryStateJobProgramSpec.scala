package com.myway.angular.sandbox.services.task.engine.program

import cats.effect.{Deferred, IO, Outcome, Ref}
import com.myway.angular.sandbox.services.task.engine.dsl.*
import munit.CatsEffectSuite
import org.scalatest.matchers.should.Matchers
import cats.syntax.all.*

import java.util.UUID

class MemoryStateJobProgramSpec extends CatsEffectSuite with Matchers:

  private def scheduled(id: JobId): Scheduled[IO] = Scheduled(id, IO.unit)

  private def running(id: JobId): IO[Running[IO]] =
    for
      fiber   <- IO.unit.start
      outcome <- Deferred[IO, Outcome[IO, Throwable, Unit]]
    yield Running(id, fiber, outcome)

  private def id: JobId = JobId(UUID.randomUUID())

  test("enqueue preserves jobs in FIFO order and dequeue returns None when empty"):
    val first               = scheduled(id)
    val second              = scheduled(id)
    val state: StateJob[IO] = MemoryStateJobProgram[IO](maxRunningJobs = 2)

    for
      ref          <- Ref.of[IO, StateJob[IO]](state)
      _            <- ref.flatModify(_.enqueue(first))
      _            <- ref.flatModify(_.enqueue(second))
      firstResult  <- ref.flatModify(_.dequeue)
      secondResult <- ref.flatModify(_.dequeue)
      noJob        <- ref.flatModify(_.dequeue)
    yield
      firstResult shouldBe Some(first)
      secondResult shouldBe Some(second)
      noJob shouldBe None

  test("addRunning records a running job"):
    val job = id

    for
      runningJob <- running(job)
      state             = MemoryStateJobProgram[IO](maxRunningJobs = 1)
      (updated, result) = state.addRunning(runningJob)
      _ <- result
    yield updated.asInstanceOf[MemoryStateJobProgram[IO]].runningJobs shouldBe Map(
      job -> runningJob
    )

  test("addRunning fails when the job is already running"):
    val job = id

    for
      runningJob <- running(job)
      state                  = MemoryStateJobProgram[IO](maxRunningJobs = 1)
      (updated, firstResult) = state.addRunning(runningJob)
      _ <- firstResult
      (_, duplicateResult) = updated.addRunning(runningJob)
      error <- duplicateResult.attempt
    yield error.swap.toOption.map(_.getMessage) shouldBe Some(s"Already running:$job ")

  test("complete removes and returns the matching running job"):
    val job = id

    for
      runningJob <- running(job)
      state                    = MemoryStateJobProgram[IO](maxRunningJobs = 1)
      (withRunning, addResult) = state.addRunning(runningJob)
      _ <- addResult
      completed                 = Completed[IO](job, Outcome.Canceled())
      (updated, completeResult) = withRunning.complete(completed)
      removed <- completeResult
    yield
      removed shouldBe Some(runningJob)
      updated.asInstanceOf[MemoryStateJobProgram[IO]].runningJobs shouldBe empty

  test("complete fails when the job is not running"):
    val job         = id
    val state       = MemoryStateJobProgram[IO](maxRunningJobs = 1)
    val completed   = Completed[IO](job, Outcome.Canceled())
    val (_, result) = state.complete(completed)

    result.attempt.map { error =>
      error.swap.toOption.map(_.getMessage) shouldBe Some(s"No running:$job ")
    }
