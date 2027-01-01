import { CommonModule } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { JobDto, TaskCommandService } from './task-command.service';

@Component({
  selector: 'app-task-command',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './task-command.component.html',
  styleUrl: './task-command.component.css',
})
export class TaskCommandComponent implements OnInit {
  taskDescription = '';
  jobs: JobDto[] = [];
  submitError = false;
  submitting = false;

  constructor(private readonly taskCommandService: TaskCommandService) {}

  ngOnInit(): void {
    this.taskCommandService.getSnapshot().subscribe({
      next: (jobs) => {
        this.jobs = jobs;
      },
      error: () => {
        this.submitError = true;
      },
    });
  }

  submitTask(): void {
    this.submitting = true;
    this.submitError = false;

    this.taskCommandService.submitTask(this.taskDescription).subscribe({
      next: (job) => {
        this.jobs = [job, ...this.jobs];
        this.submitting = false;
      },
      error: () => {
        this.submitError = true;
        this.submitting = false;
      },
    });
  }
}
