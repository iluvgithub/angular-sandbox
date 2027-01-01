package com.myway.angular.sandbox.services.task.engine.program

import cats.effect.kernel.Clock
import cats.effect.testkit.TestControl
import cats.effect.{IO, Outcome, Ref}
import com.myway.angular.sandbox.services.task.engine.dsl.{JobFactory, JobId}
import com.myway.angular.sandbox.services.task.engine.interpreter.*
import munit.CatsEffectSuite
import org.scalatest.matchers.should.Matchers
import cats.effect.kernel.Clock

import scala.concurrent.duration.*

class JobFactoryProgramSpec extends CatsEffectSuite with Matchers:

  val factory: JobFactory[IO] = JobFactoryProgram(IoTaskStarter, Clock[IO]())

  test("create assigns an id and preserves the task effects"):
    for
      counter   <- Ref.of[IO, Int](0)
      scheduled <- factory.create(counter.update(_ + 1), "")
      runCount0 <- counter.get
      _         <- scheduled.task
      runCount1 <- counter.get
    yield
      scheduled.id.uuid should not be null
      runCount0 shouldBe 0
      runCount1 shouldBe 1

  test("start runs the task and records its exit outcome"):
    for
      counter   <- Ref.of[IO, Int](0)
      scheduled <- factory.create(counter.update(_ + 1), "")
      running   <- factory.start(scheduled)
      outcome   <- running.deferredOutcome.get
      runCount1 <- counter.get
    yield
      running.id shouldBe scheduled.id
      runCount1 shouldBe 1
      outcome match
        case Outcome.Succeeded(_) => ()
        case other                => fail(s"expected successful outcome, got $other")

  test("await returns a completed job with the recorded outcome"):
    for
      counter   <- Ref.of[IO, Int](0)
      scheduled <- factory.create(counter.update(_ + 1), "functionaId")
      running   <- factory.start(scheduled)
      completed <- factory.await(running)
    yield
      scheduled.functionalId shouldBe "functionaId"
      running.functionalId shouldBe scheduled.functionalId
      completed.id shouldBe scheduled.id
      completed.functionalId shouldBe scheduled.functionalId
      completed.outcome match
        case Outcome.Succeeded(_) => ()
        case other                => fail(s"expected successful outcome, got $other")

  test("await returns an in error job with the recorded outcome"):
    for
      scheduled <- factory.create(IO.raiseError(new RuntimeException("My mistake")), "")
      running   <- factory.start(scheduled)
      completed <- factory.await(running)
    yield
      completed.id shouldBe scheduled.id
      completed.outcome match
        case Outcome.Errored(e) => e.getMessage shouldBe "My mistake"
        case other              => fail(s"expected error outcome, got $other")

  test("cancel whilst awaiting results"):
    val program =
      for
        started  <- Ref.of[IO, Boolean](false)
        finished <- Ref.of[IO, Boolean](false)
        scheduled <- factory.create(
          IO.sleep(2.seconds) >> started.set(true) >> IO.sleep(3.seconds) >> finished.set(true),
          ""
        )
        running      <- factory.start(scheduled)
        _            <- IO.sleep(1.second)
        taskStarted0 <- started.get
        waiter       <- factory.await(running).start
        _            <- IO.sleep(3.second)
        taskStarted1 <- started.get
        _            <- factory.cancel(running)
        completed    <- waiter.joinWithNever
        taskFinished <- finished.get
      yield (taskStarted0, taskStarted1, completed, taskFinished)

    TestControl.executeEmbed(program).map {
      case (taskStarted0, taskStarted1, completed, taskFinished) =>
        taskStarted0 shouldBe false
        taskStarted1 shouldBe true
        taskFinished shouldBe false
        completed.outcome match
          case Outcome.Canceled() => ()
          case other              => fail(s"expected canceled outcome, got $other")
    }
