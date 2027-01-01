package com.myway.angular.sandbox.services.task.engine.runner
import cats.effect.kernel.Clock
import cats.effect.{IO, IOApp, Ref}
import com.myway.angular.sandbox.services.task.engine.dsl.*
import com.myway.angular.sandbox.services.task.engine.interpreter.IoTaskStarter
import com.myway.angular.sandbox.services.task.engine.program.{JobFactoryProgram, JobRunnerProgram, MemoryStateJobProgram}
import fs2.Stream

import scala.concurrent.duration.{DurationInt, FiniteDuration}
object TaskRunnerMain extends IOApp.Simple:

  private val nbTasks: Int                       = 100
  private val nbParallel: Int                    = 4
  private val taskDuration: FiniteDuration       = 400.millis
  private val jobFactory: JobFactory[IO]         = JobFactoryProgram(IoTaskStarter, Clock[IO]())
  private val pulsePeriod: FiniteDuration        = 10.millis
  private val taskCreationPeriod: FiniteDuration = 100.millis

  override def run: IO[Unit] =
    for
      start      <- IO.monotonic
      refNbTasks <- Ref.of[IO, Int](0)
      refState   <- Ref.of[IO, StateJob[IO]](MemoryStateJobProgram[IO]())
      runner = JobRunnerProgram(jobFactory, refState, nbParallel)

      scheduler = (task: IO[Int], funId: String) => runner.schedule(onSchedule)(task, funId)
      str = makePulse(taskCreationPeriod)
        .take(nbTasks)
        .evalMap(i => scheduler(makeTask(i), s"FunId:$i"))
      _ <- str.compile.drain.start // FORK

      processor = runner.process(onRunning, c => refNbTasks.update(_ + 1) >> onComplete(c))
      _ <- processor(makePulse(pulsePeriod).map(_ => ())).compile.drain.start // FORK

      _ <- waitUntilComplete(refNbTasks)

      end <- IO.monotonic
      _   <- IO.println(s"Elapsed: ${(end - start).toMillis} milliseconds")
    yield ()

  private def makePulse(duration: FiniteDuration): Stream[IO, Int] =
    Stream.iterate(0)(_ + 1).evalMap(i => IO.sleep(duration) >> IO(i))

  private def makeTask(i: Int): IO[Int] = IO.sleep(taskDuration) >> IO(i)

  private val onSchedule: Scheduled[IO] => IO[Unit] = scheduled =>
    IO.println(s"Scheduled job${scheduled.id}. funcId[${scheduled.functionalId}]")

  private val onRunning: Running[IO] => IO[Unit] = running =>
    IO.println(s"Start running job${running.id}. funcId[${running.functionalId}]")

  private val onComplete: Completed[IO] => IO[Unit] = complete =>
    IO.println(s"Complete job${complete.id}. func[${complete.functionalId}]")

  private def waitUntilComplete(refNbTasks: Ref[IO, Int]): IO[Unit] =
    for
      n <- refNbTasks.get
      _ <-
        if n >= nbTasks then IO.unit
        else IO.sleep(10.millis) >> waitUntilComplete(refNbTasks)
    yield ()
