package com.myway.angular.sandbox.server

import cats.effect.*
import cats.syntax.semigroupk.*
import com.myway.angular.sandbox.services.chat.ChatService
import com.myway.angular.sandbox.services.grid.RandomValueGridService
import com.myway.angular.sandbox.services.grid.RandomValueGridServiceInstance.{ColsParam, RowsParam}
import com.myway.angular.sandbox.services.onoffstream.{OnOffState, OnOffStateUtil}
import com.myway.angular.sandbox.services.uppercase.UpperCaseService
import com.myway.angular.sandbox.services.task.TaskOrderService
import com.myway.angular.sandbox.services.task.SnapshotJobService
import com.myway.angular.sandbox.services.task.RealTimeJobService
import com.myway.angular.sandbox.services.task.dto.TaskOrderRequest
import com.myway.angular.sandbox.services.task.dto.dsl.{JobDto, JobStatus}
import com.myway.angular.sandbox.services.task.dto.dsl.JobDto.given
import fs2.concurrent.Topic
import io.circe.generic.auto.*
import io.circe.syntax.*
import org.http4s.*
import org.http4s.circe.CirceEntityCodec.circeEntityEncoder
import org.http4s.circe.*
import org.http4s.dsl.io.*
import org.http4s.headers.`Content-Type`
import org.http4s.server.middleware.CORS
import org.http4s.server.staticcontent.resourceServiceBuilder
import sttp.tapir.*
import sttp.tapir.generic.auto.*
import sttp.tapir.json.circe.*
import sttp.tapir.server.http4s.Http4sServerInterpreter
import sttp.tapir.swagger.bundle.SwaggerInterpreter

case class Routes(
  upperCaseService: UpperCaseService,
  randomValueGridService: RandomValueGridService,
  chatService: ChatService,
  taskOrderService: TaskOrderService[IO],
  snapshotJobService: SnapshotJobService[IO],
  realTimeJobService: RealTimeJobService[IO]
):

  private given Schema[JobStatus] =
    Schema.derivedEnumeration[JobStatus](encode = Some((status: JobStatus) => status.status))

  def routes(
    topicsMap: Map[String, Topic[IO, String]],
    onOffState: OnOffState
  ): HttpRoutes[IO] =
    swaggerRoutes <+> corsRoutes(apiRoutes(topicsMap)) <+> corsRoutes(
      routesOnOff(onOffState)
    ) <+> corsRoutes(
      taskSubmitRoutes
    ) <+> corsRoutes(
      taskSnapshotRoutes
    ) <+> corsRoutes(taskStreamRoutes) <+> staticAssetRoutes <+> indexFallbackRoute

  private def apiRoutes(topicsMap: Map[String, Topic[IO, String]]): HttpRoutes[IO] =
    HttpRoutes.of[IO] {

      case GET -> Root / "api" / "stream" :? RowsParam(rowsParam) +& ColsParam(
            colsParam
          ) =>
        randomValueGridService.respond(rowsParam, colsParam)

      case req @ POST -> Root / "api" / "uppercase" =>
        upperCaseService.respond(req)

      case GET -> Root / "api" / "health" =>
        Ok(Map("status" -> "ok").asJson)
          .map(_.withContentType(`Content-Type`(MediaType.application.json)))

      case GET -> Root / "api" / "chat" / room / "stream" =>
        chatService.subscribe(topicsMap, room)

      // POST /api/chat/send  {"room": "Asterix", "text": "..."} - publish to that room
      case req @ POST -> Root / "api" / "chat" / "send" =>
        chatService.sendMessage(topicsMap, req)

    }

  private def routesOnOff(state: OnOffState): HttpRoutes[IO] =
    HttpRoutes.of[IO] {

      // GET /api/onstream/ -> IO[Response[IO]]
      case GET -> Root / "api" / "onstream" =>
        state.turnOn *> Ok(Map("status" -> "on").asJson)

      // GET /api/offstream/ -> IO[Response[IO]]
      case GET -> Root / "api" / "offstream" =>
        state.turnOff *> Ok(Map("status" -> "off").asJson)

      // GET /api/onoffstream/ -> IO[Response[IO]] streaming SSE
      case GET -> Root / "api" / "onoffstream" =>
        OnOffStateUtil.prepareRoute(state)

      case GET -> Root / "api" / "ison" =>
        state.isOn.flatMap(b => Ok(Map("status" -> b)))
    }

  private val taskSubmitRoutes: HttpRoutes[IO] = HttpRoutes.of[IO] {
    case req @ POST -> Root / "api" / "tasksubmit" =>
      taskOrderService.respond(req)
  }

  private val taskSnapshotRoutes: HttpRoutes[IO] = HttpRoutes.of[IO] {
    case GET -> Root / "api" / "tasks" =>
      snapshotJobService.snapshot.flatMap(Ok(_))
  }

  private val taskStreamRoutes: HttpRoutes[IO] = HttpRoutes.of[IO] {
    case GET -> Root / "api" / "tasks" / "stream" =>
      Ok(realTimeJobService.jobs.map(job => ServerSentEvent(data = Some(job.asJson.noSpaces))))
  }

  private def corsRoutes(routes: HttpRoutes[IO]): HttpRoutes[IO] =
    CORS.policy.withAllowOriginAll
      .withAllowCredentials(false)
      .apply(routes)

  /** Serves the compiled Angular assets from src/main/resources/static (classpath resource
    * "/static"), which is populated at build time by copying frontend/dist/frontend into this
    * module's resources.
    */
  private val staticAssetRoutes: HttpRoutes[IO] =
    resourceServiceBuilder[IO]("/static").toRoutes

  /** Fallback: serve index.html for any other GET request, so Angular's client-side router works on
    * deep links / page refreshes.
    */
  private val indexFallbackRoute: HttpRoutes[IO] = HttpRoutes.of[IO] { case req @ GET -> _ =>
    StaticFile
      .fromResource[IO]("/static/index.html", Some(req))
      .getOrElseF(NotFound())
  }

  private val documentedEndpoints = List(
    endpoint.get
      .in("api" / "stream")
      .in(query[Option[Int]]("rows"))
      .in(query[Option[Int]]("cols"))
      .out(stringBody)
      .name("Stream random grid values (SSE)"),
    endpoint.post
      .in("api" / "uppercase")
      .in(jsonBody[Map[String, String]])
      .out(jsonBody[Map[String, String]])
      .name("Uppercase text"),
    endpoint.get
      .in("api" / "health")
      .out(jsonBody[Map[String, String]])
      .name("Health check"),
    endpoint.get
      .in("api" / "chat" / path[String]("room") / "stream")
      .out(stringBody)
      .name("Subscribe to chat room (SSE)"),
    endpoint.post
      .in("api" / "chat" / "send")
      .in(jsonBody[Map[String, String]])
      .out(jsonBody[Map[String, String]])
      .name("Send chat message"),
    endpoint.get
      .in("api" / "onstream")
      .out(jsonBody[Map[String, String]])
      .name("Turn stream on"),
    endpoint.get
      .in("api" / "offstream")
      .out(jsonBody[Map[String, String]])
      .name("Turn stream off"),
    endpoint.get
      .in("api" / "onoffstream")
      .out(stringBody)
      .name("Observe on/off stream (SSE)"),
    endpoint.get
      .in("api" / "ison")
      .out(jsonBody[Map[String, Boolean]])
      .name("Get stream state"),
    endpoint.post
      .in("api" / "tasksubmit")
      .in(jsonBody[TaskOrderRequest])
      .out(jsonBody[JobDto])
      .name("Submit task"),
    endpoint.get
      .in("api" / "tasks")
      .out(jsonBody[List[JobDto]])
      .name("Get task snapshot"),
    endpoint.get
      .in("api" / "tasks" / "stream")
      .out(stringBody)
      .name("Stream task updates (SSE)")
  )

  private val swaggerRoutes: HttpRoutes[IO] =
    Http4sServerInterpreter[IO]().toRoutes(
      SwaggerInterpreter()
        .fromEndpoints[IO](documentedEndpoints, "Angular Sandbox API", "1.0.0")
    )
