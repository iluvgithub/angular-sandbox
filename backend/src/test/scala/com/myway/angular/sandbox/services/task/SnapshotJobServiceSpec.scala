package com.myway.angular.sandbox.services.task

import cats.effect.{IO, Ref}
import com.myway.angular.sandbox.services.task.dto.dsl.ScheduledDto
import com.myway.angular.sandbox.services.task.dto.program.JobDisplayerProgram
import com.myway.angular.sandbox.services.task.engine.dsl.{JobFactory, StateJob}
import com.myway.angular.sandbox.services.task.engine.interpreter.IoTaskStarter
import com.myway.angular.sandbox.services.task.engine.program.{JobFactoryProgram, MemoryStateJobProgram}
import munit.CatsEffectSuite
import org.scalatest.matchers.should.Matchers

class SnapshotJobServiceSpec extends CatsEffectSuite with Matchers:

  test("snapshot converts jobs currently held in shared state into DTOs"):
    for
      state <- Ref.of[IO, StateJob[IO]](MemoryStateJobProgram[IO]())
      jobFactory: JobFactory[IO] = JobFactoryProgram(IoTaskStarter)
      scheduled <- jobFactory.create(IO.unit)
      _         <- state.flatModify(_.enqueue(scheduled))
      service = SnapshotJobServiceInstance(state, JobDisplayerProgram[IO])
      jobs <- service.snapshot
    yield jobs shouldBe List(ScheduledDto(scheduled.id.uuid))
