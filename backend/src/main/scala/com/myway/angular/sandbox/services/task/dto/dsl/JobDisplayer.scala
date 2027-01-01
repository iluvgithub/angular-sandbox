package com.myway.angular.sandbox.services.task.dto.dsl

import com.myway.angular.sandbox.services.task.engine.dsl.Job

trait JobDisplayer[F[_]]:
  def convert(job: Job[F]): JobDto
