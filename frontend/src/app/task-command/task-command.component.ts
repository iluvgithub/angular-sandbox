import { CommonModule } from '@angular/common';
import { Component, OnDestroy, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { JobDto, TaskCommandService } from './task-command.service';
import { Subscription } from 'rxjs';

@Component({
  selector: 'app-task-command',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './task-command.component.html',
  styleUrl: './task-command.component.css',
})
export class TaskCommandComponent implements OnInit, OnDestroy {
  taskDescription = '';
  jobs: JobDto[] = [];
  submitError = false;
  submitting = false;
  private jobsSubscription?: Subscription;

  constructor(private readonly taskCommandService: TaskCommandService) {}

  ngOnInit(): void {
    this.jobsSubscription = this.taskCommandService.streamJobs().subscribe({
      next: (job) => this.upsertJob(job),
      error: () => (this.submitError = true),
    });
    this.taskCommandService.getSnapshot().subscribe({
      next: (jobs) => {
        jobs.forEach((job) => this.upsertJob(job));
      },
      error: () => {
        this.submitError = true;
      },
    });
  }

  ngOnDestroy(): void {
    this.jobsSubscription?.unsubscribe();
  }

  submitTask(): void {
    this.submitting = true;
    this.submitError = false;

    this.taskCommandService.submitTask(this.taskDescription).subscribe({
      next: (job) => {
        this.upsertJob(job);
        this.submitting = false;
      },
      error: () => {
        this.submitError = true;
        this.submitting = false;
      },
    });
  }

  private upsertJob(job: JobDto): void {
    const index = this.jobs.findIndex((existing) => existing.id === job.id);
    if (index < 0) {
      this.jobs = [job, ...this.jobs];
    } else {
      this.jobs = this.jobs.map((existing) => existing.id === job.id ? job : existing);
    }
  }
}
