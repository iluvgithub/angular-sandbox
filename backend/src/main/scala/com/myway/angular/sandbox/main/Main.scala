package com.myway.angular.sandbox.main
import cats.effect._
import com.comcast.ip4s._
import com.myway.angular.sandbox.server.Routes
import com.myway.angular.sandbox.services.chat.{ChatService, ChatServiceInstance}
import com.myway.angular.sandbox.services.grid.RandomValueGridServiceInstance
import com.myway.angular.sandbox.services.onoffstream.OnOffState
import com.myway.angular.sandbox.services.task.TaskOrderServiceInstance
import com.myway.angular.sandbox.services.task.SnapshotJobServiceInstance
import com.myway.angular.sandbox.services.task.dto.TaskOrderRequest
import com.myway.angular.sandbox.services.task.dto.program.JobDisplayerProgram
import com.myway.angular.sandbox.services.task.engine.dsl.StateJob
import com.myway.angular.sandbox.services.task.engine.interpreter.IoTaskStarter
import com.myway.angular.sandbox.services.task.engine.program.{JobFactoryProgram, MemoryStateJobProgram}
import com.myway.angular.sandbox.services.uppercase.UpperCaseServiceInstance
import org.http4s.ember.server.EmberServerBuilder
import org.http4s.implicits._
import org.http4s.server.middleware.Logger

import scala.concurrent.duration.DurationInt

object Main extends IOApp.Simple:

  private val taskDuration = 10.seconds
  private val port: Port =
    Port.fromString(sys.env.getOrElse("PORT", "8080")).getOrElse(port"8080")

  val run: IO[Unit] =
    for
      topics     <- ChatServiceInstance.buildTopics
      onOffState <- OnOffState.create
      taskState  <- Ref.of[IO, StateJob[IO]](MemoryStateJobProgram[IO]())
      jobDisplayer = JobDisplayerProgram[IO]
      taskOrderService = TaskOrderServiceInstance(
        JobFactoryProgram(IoTaskStarter),
        taskState,
        jobDisplayer,
        (_: TaskOrderRequest) => IO.sleep(taskDuration)
      )
      snapshotJobService = SnapshotJobServiceInstance(taskState, jobDisplayer)
      _ <- EmberServerBuilder
        .default[IO]
        .withHost(host"0.0.0.0")
        .withPort(port)
        .withHttpApp(
          Logger.httpApp(logHeaders = false, logBody = false)(
            Routes(
              UpperCaseServiceInstance,
              RandomValueGridServiceInstance,
              ChatServiceInstance,
              taskOrderService,
              snapshotJobService
            ).routes(topics, onOffState).orNotFound
          )
        )
        .build
        .useForever
    yield ()
