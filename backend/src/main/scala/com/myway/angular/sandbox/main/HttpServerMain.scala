package com.myway.angular.sandbox.main
import cats.effect.*
import cats.effect.std.Console
import cats.syntax.all.*
import com.comcast.ip4s.*
import com.myway.angular.sandbox.server.Routes
import com.myway.angular.sandbox.services.chat.ChatServiceInstance
import com.myway.angular.sandbox.services.grid.RandomValueGridServiceInstance
import com.myway.angular.sandbox.services.onoffstream.OnOffState
import com.myway.angular.sandbox.services.task.dto.TaskOrderRequest
import com.myway.angular.sandbox.services.task.dto.program.JobDisplayerProgram
import com.myway.angular.sandbox.services.task.engine.dsl.{Completed, Running, Scheduled, StateJob}
import com.myway.angular.sandbox.services.task.engine.interpreter.IoTaskStarter
import com.myway.angular.sandbox.services.task.engine.program.{JobFactoryProgram, JobRunnerProgram, MemoryStateJobProgram}
import com.myway.angular.sandbox.services.task.{SnapshotJobServiceInstance, TaskOrderServiceInstance}
import com.myway.angular.sandbox.services.uppercase.UpperCaseServiceInstance
import fs2.Stream
import org.http4s.ember.server.EmberServerBuilder
import org.http4s.implicits.*
import org.http4s.server.middleware.Logger

import scala.concurrent.duration.{DurationInt, FiniteDuration}

object HttpServerMain extends IOApp.Simple:

  private val taskDuration                = 10.seconds
  private val nbParallel: Int             = 4
  private val pulsePeriod: FiniteDuration = 10.millis
  private val port: Port =
    Port.fromString(sys.env.getOrElse("PORT", "8080")).getOrElse(port"8080")

  val run: IO[Unit] =
    for
      topics     <- ChatServiceInstance.buildTopics
      onOffState <- OnOffState.create
      refState   <- Ref.of[IO, StateJob[IO]](MemoryStateJobProgram[IO]())
      jobDisplayer = JobDisplayerProgram[IO]
      jobFactory   = JobFactoryProgram(IoTaskStarter)
      runner       = JobRunnerProgram(jobFactory, refState, nbParallel)
      scheduler    = runner.schedule[Unit](onSchedule)

      taskOrderService = TaskOrderServiceInstance(
        scheduler,
        jobDisplayer,
        (_: TaskOrderRequest) => IO.sleep(taskDuration)
      )

      processor = runner.process(onRunning, onComplete)
      _ <- processor(makePulse[IO](pulsePeriod).evalMap(_ => IO(()))).compile.drain.start /// FORK

      snapshotJobService = SnapshotJobServiceInstance(refState, jobDisplayer)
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

  private def makePulse[F[_]: Temporal](duration: FiniteDuration): Stream[F, Int] =
    Stream
      .constant(0)
      .map(_ + 1)
      .evalMap(i => Temporal[F].sleep(duration).as(i))

  private def onSchedule[F[_]: Console]: Scheduled[F] => F[Unit] = scheduled =>
    Console[F].println(s"Scheduled job${scheduled.id}")

  private def onRunning[F[_]: Console]: Running[F] => F[Unit] = running =>
    Console[F].println(s"Start running job${running.id}")

  private def onComplete[F[_]: Console]: Completed[F] => F[Unit] = complete =>
    Console[F].println(s"Complete job${complete.id}")
