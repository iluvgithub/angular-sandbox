package com.myway.angular.sandbox.services.task.engine.program

import cats.Id
import cats.data.Chain
import cats.effect.{Fiber, Outcome}
import com.myway.angular.sandbox.services.task.engine.dsl.*
import munit.FunSuite
import org.scalatest.matchers.should.Matchers

import java.util.UUID

class MemoryStateJobProgramSpec extends FunSuite with Matchers:

  private def emptyState(maxRunningJobs: Int = 2): MemoryStateJobProgram[Id] =
    MemoryStateJobProgram(maxRunningJobs, Chain.empty, Map.empty, Chain.empty)

  private def id: JobId = JobId(UUID.randomUUID())

  private def scheduled(jobId: JobId): Scheduled[Id] = Scheduled(jobId, ())

  private def running(jobId: JobId): Running[Id] =
    Running(jobId, null.asInstanceOf[Fiber[Id, Throwable, Unit]], null)

  private def asMemory(state: StateJob[Id]): MemoryStateJobProgram[Id] =
    state.asInstanceOf[MemoryStateJobProgram[Id]]

  test("enqueue appends scheduled jobs"):
    val first  = scheduled(id)
    val second = scheduled(id)
    val state  = asMemory(emptyState().enqueue(first).enqueue(second))

    state.scheduledJobs.toList shouldBe List(first, second)

  test("dequeue returns scheduled jobs in FIFO order"):
    val first                 = scheduled(id)
    val second                = scheduled(id)
    val (nextState, dequeued) = emptyState().enqueue(first).enqueue(second).dequeue

    dequeued shouldBe Some(first)
    asMemory(nextState).scheduledJobs.toList shouldBe List(second)

  test("dequeue does not return a job when the running limit is reached"):
    val job = scheduled(id)
    val state = emptyState(maxRunningJobs = 1)
      .enqueue(job)
      .addRunning(running(id))
    val (nextState, dequeued) = state.dequeue

    dequeued shouldBe None
    asMemory(nextState).scheduledJobs.toList shouldBe List(job)

  test("addRunning stores a running job"):
    val job   = running(id)
    val state = asMemory(emptyState().addRunning(job))

    state.runningJobs.get(job.id) shouldBe Some(job)

  test("removeRunning removes a running job"):
    val job                  = running(id)
    val (nextState, removed) = emptyState().addRunning(job).removeRunning(job.id)

    removed shouldBe Some(job)
    asMemory(nextState).runningJobs shouldBe Map.empty

  test("removeRunning returns no job when the id is not running"):
    val (nextState, removed) = emptyState().removeRunning(id)

    removed shouldBe None
    asMemory(nextState).runningJobs shouldBe Map.empty

  test("complete appends completed jobs"):
    val first  = Completed[Id](id, Outcome.Succeeded(()))
    val second = Completed[Id](id, Outcome.Canceled())
    val state  = asMemory(emptyState().complete(first).complete(second))

    state.completedJobs.toList shouldBe List(first, second)
