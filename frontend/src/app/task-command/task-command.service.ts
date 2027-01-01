import { Injectable, NgZone } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { map, Observable } from 'rxjs';

export interface TaskOrderRequest {
  taskDescription: string;
}

export interface JobDto {
  id: string;
  status: string;
  createdAt: string;
  functionalId: string;
}

function decodeJobDto(value: unknown): JobDto {
  if (
    typeof value !== 'object' ||
    value === null ||
    !('id' in value) ||
    !('status' in value) ||
    !('createdAt' in value) ||
    !('functionalId' in value) ||
    typeof value.id !== 'string' ||
    typeof value.status !== 'string' ||
    typeof value.createdAt !== 'string' ||
    typeof value.functionalId !== 'string'
  ) {
    throw new Error('Invalid job DTO received from the server.');
  }

  return {
    id: value.id,
    status: value.status,
    createdAt: value.createdAt,
    functionalId: value.functionalId,
  };
}

@Injectable({ providedIn: 'root' })
export class TaskCommandService {
  private readonly submitUrl = '/api/tasksubmit';
  private readonly snapshotUrl = '/api/tasks';
  private readonly streamUrl = '/api/tasks/stream';

  constructor(private readonly http: HttpClient, private readonly zone: NgZone) {}

  submitTask(taskDescription: string): Observable<JobDto> {
    const request: TaskOrderRequest = { taskDescription };
    return this.http.post<unknown>(this.submitUrl, request).pipe(map(decodeJobDto));
  }

  getSnapshot(): Observable<JobDto[]> {
    return this.http.get<unknown>(this.snapshotUrl).pipe(
      map((value) => {
        if (!Array.isArray(value)) {
          throw new Error('Invalid job snapshot received from the server.');
        }
        return value.map(decodeJobDto);
      }),
    );
  }

  streamJobs(): Observable<JobDto> {
    return new Observable<JobDto>((subscriber) => {
      const eventSource = new EventSource(this.streamUrl);
      eventSource.onmessage = (event) => {
        try {
          this.zone.run(() => subscriber.next(decodeJobDto(JSON.parse(event.data) as unknown)));
        } catch (error) {
          this.zone.run(() => subscriber.error(error));
        }
      };
      eventSource.onerror = (error) => this.zone.run(() => console.warn('Task SSE connection issue', error));
      return () => eventSource.close();
    });
  }
}
