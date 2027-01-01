import { Injectable, NgZone } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface TaskOrderRequest {
  taskDescription: string;
}

export interface JobDto {
  id: string;
  status: string;
  createdAt: string;
  functionalId: string;
}

@Injectable({ providedIn: 'root' })
export class TaskCommandService {
  private readonly submitUrl = '/api/tasksubmit';
  private readonly snapshotUrl = '/api/tasks';
  private readonly streamUrl = '/api/tasks/stream';

  constructor(private readonly http: HttpClient, private readonly zone: NgZone) {}

  submitTask(taskDescription: string): Observable<JobDto> {
    const request: TaskOrderRequest = { taskDescription };
    return this.http.post<JobDto>(this.submitUrl, request);
  }

  getSnapshot(): Observable<JobDto[]> {
    return this.http.get<JobDto[]>(this.snapshotUrl);
  }

  streamJobs(): Observable<JobDto> {
    return new Observable<JobDto>((subscriber) => {
      const eventSource = new EventSource(this.streamUrl);
      eventSource.onmessage = (event) => {
        try {
          this.zone.run(() => subscriber.next(JSON.parse(event.data) as JobDto));
        } catch (error) {
          this.zone.run(() => subscriber.error(error));
        }
      };
      eventSource.onerror = (error) => this.zone.run(() => console.warn('Task SSE connection issue', error));
      return () => eventSource.close();
    });
  }
}
