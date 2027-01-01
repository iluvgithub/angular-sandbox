package com.myway.angular.sandbox.services.task

import cats.effect.{IO, Ref}
import com.myway.angular.sandbox.services.task.dto.dsl.ScheduledDto
import com.myway.angular.sandbox.services.task.dto.program.JobDisplayerProgram
import com.myway.angular.sandbox.services.task.engine.dsl.{JobFactory, StateJob}
import com.myway.angular.sandbox.services.task.engine.interpreter.IoTaskStarter
import com.myway.angular.sandbox.services.task.engine.program.{JobFactoryProgram, MemoryStateJobProgram}
import munit.CatsEffectSuite
import org.scalatest.matchers.should.Matchers
import cats.effect.kernel.Clock
import org.mockito.MockitoSugar.mock

import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchersSugar.any
import org.mockito.MockitoSugar.{mock, verify, when}
import org.scalatest.matchers.should.Matchers

import java.time.Instant

class SnapshotJobServiceSpec extends CatsEffectSuite with Matchers:

  test("snapshot converts jobs currently held in shared state into DTOs"):
    val instant: Instant = Instant.EPOCH
    val clock: Clock[IO] = mock[Clock[IO]]
    when(clock.realTimeInstant).thenReturn(IO(instant))
    for
      state <- Ref.of[IO, StateJob[IO]](MemoryStateJobProgram[IO]())
      jobFactory: JobFactory[IO] = JobFactoryProgram(IoTaskStarter, clock)
      scheduled <- jobFactory.create(IO.unit, "")
      _         <- state.flatModify(_.enqueue(scheduled))
      service = SnapshotJobServiceInstance(state, JobDisplayerProgram[IO])
      jobs <- service.snapshot
    yield jobs shouldBe List(ScheduledDto(scheduled.id.uuid, "", instant))
