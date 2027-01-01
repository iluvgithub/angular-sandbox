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
import com.myway.angular.sandbox.services.task.engine.dsl.*
import com.myway.angular.sandbox.services.task.engine.interpreter.IoTaskStarter
import com.myway.angular.sandbox.services.task.engine.program.{JobFactoryProgram, JobRunnerProgram, MemoryStateJobProgram}
import com.myway.angular.sandbox.services.task.{RealTimeJobServiceInstance, SnapshotJobServiceInstance, TaskOrderServiceInstance}
import com.myway.angular.sandbox.services.uppercase.UpperCaseServiceInstance
import fs2.Stream
import fs2.concurrent.Topic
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
      jobEvents  <- Topic[IO, Job[IO]]
      onOffState <- OnOffState.create
      refState   <- Ref.of[IO, StateJob[IO]](MemoryStateJobProgram[IO]())
      jobDisplayer = JobDisplayerProgram[IO]
      jobFactory   = JobFactoryProgram(IoTaskStarter, Clock[IO]())
      runner       = JobRunnerProgram(jobFactory, refState, nbParallel)
      scheduler = (task: IO[Unit], funId: String) =>
        runner.schedule[Unit](job => publishJob(jobEvents, job) *> onSchedule(job))(task, funId)

      taskOrderService = TaskOrderServiceInstance(
        scheduler,
        jobDisplayer,
        (_: TaskOrderRequest) => IO.sleep(taskDuration)
      )

      processor = runner.process(
        job => publishJob(jobEvents, job) *> onRunning(job),
        job => publishJob(jobEvents, job) *> onComplete(job)
      )
      _ <- processor(makePulse[IO](pulsePeriod).evalMap(_ => IO(()))).compile.drain.start /// FORK

      snapshotJobService = SnapshotJobServiceInstance(refState, jobDisplayer)
      realTimeJobService = RealTimeJobServiceInstance(
        jobEvents.subscribe(maxQueued = nbParallel),
        jobDisplayer
      )
      topicsChat         <- ChatServiceInstance.buildTopics
      topicsRealTimeJobs <- taskOrderService.buildTopics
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
              snapshotJobService,
              realTimeJobService
            ).routes(topicsChat ++ topicsRealTimeJobs, onOffState).orNotFound
          )
        )
        .build
        .useForever
    yield ()

  private def makePulse[F[_]: Temporal](duration: FiniteDuration): Stream[F, Int] =
    Stream
      .iterate(0)
      .map(_ + 1)
      .evalMap(i => Temporal[F].sleep(duration).as(i))

  private def publishJob[F[_]](
    topic: fs2.concurrent.Topic[IO, com.myway.angular.sandbox.services.task.engine.dsl.Job[IO]],
    job: com.myway.angular.sandbox.services.task.engine.dsl.Job[IO]
  ): IO[Unit] = topic.publish1(job).void

  private def onSchedule[F[_]: Console](scheduled: Scheduled[F]): F[Unit] =
    Console[F].println(s"Scheduled job${scheduled.id}")

  private def onRunning[F[_]: Console](running: Running[F]): F[Unit] =
    Console[F].println(s"Start running job${running.id}")

  private def onComplete[F[_]: Console](complete: Completed[F]): F[Unit] =
    Console[F].println(s"Complete job${complete.id}")
