package com.myway.angular.sandbox.services.task.engine.interpreter

import cats.effect.{Deferred, IO, Outcome, Ref}
import com.myway.angular.sandbox.services.task.engine.dsl.TaskStarter
import munit.CatsEffectSuite
import org.scalatest.matchers.should.Matchers

import scala.concurrent.duration.*

class IoTaskStarterSpec extends CatsEffectSuite with Matchers:

  val taskStarter: TaskStarter[IO] = IoTaskStarter

  test("start runs the task and records successful completion"):
    for
      completed <- Deferred[IO, Outcome[IO, Throwable, Unit]]
      counter   <- Ref.of[IO, Int](0)
      _ <- taskStarter.start(counter.update(_ + 1), outcome => completed.complete(outcome).void)
      outcome  <- completed.get
      runCount <- counter.get
    yield
      runCount shouldBe 1
      outcome match
        case Outcome.Succeeded(_) => ()
        case other                => fail(s"expected successful outcome, got $other")

  test("start records failed completion"):
    for
      completed <- Deferred[IO, Outcome[IO, Throwable, Unit]]
      fiber <- taskStarter.start(
        IO.raiseError(new RuntimeException("task failed")),
        outcome => completed.complete(outcome).void
      )
      outcome <- completed.get
      joined  <- fiber.join
    yield
      outcome match
        case Outcome.Errored(error) => error.getMessage shouldBe "task failed"
        case other                  => fail(s"expected error outcome, got $other")
      joined match
        case Outcome.Errored(error) => error.getMessage shouldBe "task failed"
        case other                  => fail(s"expected errored fiber, got $other")

  test("start records canceled completion"):
    for
      completed <- Deferred[IO, Outcome[IO, Throwable, Unit]]
      fiber   <- taskStarter.start(IO.sleep(5.seconds), outcome => completed.complete(outcome).void)
      _       <- fiber.cancel
      outcome <- completed.get
    yield outcome match
      case Outcome.Canceled() => succeed
      case other              => fail(s"expected canceled outcome, got $other")
