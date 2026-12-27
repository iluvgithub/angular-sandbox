package com.myway.angular.sandbox.services.onoffstream

import cats.effect.{IO, Ref}
import fs2.Stream
import fs2.concurrent.SignallingRef
import io.circe.generic.auto._
import io.circe.syntax._
import org.http4s.headers.`Content-Type`
import org.http4s.{MediaType, Response, Status}

import scala.concurrent.duration._

final case class StreamTick(tick: Long, timestamp: String, streaming: Boolean)

trait OnOffState {
  def dataStream: Stream[IO, StreamTick]
  def turnOn: IO[Unit]
  def turnOff: IO[Unit]
  def isOn: IO[String]
}

final class OnOffStateImpl(
    streamingFlag: SignallingRef[
      IO,
      Boolean
    ], // <-- must be SignallingRef, not Ref
    tickCounter: Ref[IO, Long]
) extends OnOffState {

  override def turnOn: IO[Unit] =
    IO.println("turn on") >> streamingFlag.set(true)

  override def turnOff: IO[Unit] =
    IO.println("turn off") >> streamingFlag.set(false)

  override def dataStream: Stream[IO, StreamTick] =
    Stream
      .awakeEvery[IO](2.seconds)
      .pauseWhen(streamingFlag.map(isOn => !isOn))
      .evalMap { _ =>
        tickCounter
          .updateAndGet(_ + 1)
          .map(n => StreamTick(n, java.time.Instant.now.toString, true))
      }

  override def isOn: IO[String] =
    streamingFlag.get.map(b => if (b) "on" else "off")
}

object OnOffState {
  def create: IO[OnOffState] =
    for {
      flag <- SignallingRef.of[IO, Boolean](
        true
      ) // <-- must be SignallingRef.of, not Ref.of
      counter <- Ref.of[IO, Long](0L)
    } yield new OnOffStateImpl(flag, counter)
}

object OnOffStateUtil {

  def prepareRoute(state: OnOffState): IO[Response[IO]] = {
    val sseStream: Stream[IO, Byte] =
      state.dataStream
        .map(tick => s"data: ${tick.asJson.noSpaces}\n\n")
        .through(fs2.text.utf8.encode)
    IO.pure(
      Response[IO](Status.Ok)
        .withEntity(sseStream)
        .withContentType(`Content-Type`(MediaType.`text/event-stream`))
    )
  }
}
