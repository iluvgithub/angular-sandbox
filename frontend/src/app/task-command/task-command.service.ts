import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface TaskOrderRequest {
  taskDescription: string;
}

export interface JobDto {
  id: string;
  status: string;
}

@Injectable({ providedIn: 'root' })
export class TaskCommandService {
  private readonly submitUrl = '/api/tasksubmit';
  private readonly snapshotUrl = '/api/tasks';

  constructor(private readonly http: HttpClient) {}

  submitTask(taskDescription: string): Observable<JobDto> {
    const request: TaskOrderRequest = { taskDescription };
    return this.http.post<JobDto>(this.submitUrl, request);
  }

  getSnapshot(): Observable<JobDto[]> {
    return this.http.get<JobDto[]>(this.snapshotUrl);
  }
}
