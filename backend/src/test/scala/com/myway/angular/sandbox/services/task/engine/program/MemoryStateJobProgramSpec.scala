package com.myway.angular.sandbox.services.task.engine.program

import cats.effect.{Deferred, IO, Outcome, Ref}
import com.myway.angular.sandbox.services.task.engine.dsl.*
import munit.CatsEffectSuite
import org.scalatest.matchers.should.Matchers

import java.time.Instant
import java.util.UUID

class MemoryStateJobProgramSpec extends CatsEffectSuite with Matchers:

  private def scheduled(id: JobId): Scheduled[IO] = Scheduled(id, "", Instant.EPOCH, IO.unit)

  private def running(id: JobId): IO[Running[IO]] =
    for
      fiber   <- IO.unit.start
      outcome <- Deferred[IO, Outcome[IO, Throwable, Unit]]
    yield Running(id, "", Instant.EPOCH, fiber, outcome)

  private def generateId: JobId = JobId(UUID.randomUUID())

  val state: StateJob[IO] = MemoryStateJobProgram[IO]()

  test("enqueue preserves jobs in FIFO order and dequeue returns None when empty"):
    val first  = scheduled(generateId)
    val second = scheduled(generateId)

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

  test("addRunning records a running job then complete"):
    val jobId: JobId        = generateId
    val state: StateJob[IO] = MemoryStateJobProgram[IO]()
    for
      ref        <- Ref.of[IO, StateJob[IO]](state)
      runningJob <- running(jobId)
      _          <- ref.flatModify(_.addRunning(runningJob))
      opt        <- ref.flatModify(_.complete(Completed(jobId, "", Instant.EPOCH, null)))
    yield
      opt.isDefined shouldBe true
      opt.get.id shouldBe jobId

  test("addRunning fails when the job is already running"):
    val jobId: JobId = generateId
    for
      ref        <- Ref.of[IO, StateJob[IO]](state)
      runningJob <- running(jobId)
      _          <- ref.flatModify(_.addRunning(runningJob))
      e          <- ref.flatModify(_.addRunning(runningJob)).attempt
    yield e.fold(_.getMessage, _ => "") shouldBe s"Already running:JobId(${jobId.uuid})"

  test("complete removes and returns the matching running job"):
    val job = generateId
    for
      ref        <- Ref.of[IO, StateJob[IO]](state)
      runningJob <- running(job)
      _          <- ref.flatModify(_.addRunning(runningJob))
      completed = Completed[IO](job, "", Instant.EPOCH, Outcome.Canceled())
      removed <- ref.flatModify(_.complete(completed))
    yield removed shouldBe Some(runningJob)

  test("complete fails when the job is not running"):
    val jobId                    = generateId
    val state: StateJob[IO]      = MemoryStateJobProgram[IO]()
    val completed: Completed[IO] = Completed[IO](jobId, "", Instant.EPOCH, Outcome.Canceled())
    val result: IO[Option[Running[IO]]] = state.complete(completed)._2

    result.attempt.map(_.swap.toOption.map(_.getMessage) shouldBe Some(s"No running:$jobId "))

  test("snapshot reports scheduled, running, and completed jobs"):
    val jobId    = generateId
    val queued   = scheduled(jobId)
    val finished = Completed[IO](jobId, "", Instant.EPOCH, Outcome.Succeeded(IO.unit))

    for
      ref               <- Ref.of[IO, StateJob[IO]](state)
      initial           <- ref.get.map(_.snapshot)
      _                 <- ref.flatModify(_.enqueue(queued))
      scheduledSnapshot <- ref.get.map(_.snapshot)
      _                 <- ref.flatModify(_.dequeue)
      runningJob        <- running(jobId)
      _                 <- ref.flatModify(_.addRunning(runningJob))
      runningSnapshot   <- ref.get.map(_.snapshot)
      _                 <- ref.flatModify(_.complete(finished))
      completedSnapshot <- ref.get.map(_.snapshot)
    yield
      initial shouldBe empty
      scheduledSnapshot shouldBe List(queued)
      runningSnapshot shouldBe List(runningJob)
      completedSnapshot shouldBe List(finished)
