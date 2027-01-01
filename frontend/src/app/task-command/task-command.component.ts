import { CommonModule } from '@angular/common';
import { Component } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { JobDto, TaskCommandService } from './task-command.service';

@Component({
  selector: 'app-task-command',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './task-command.component.html',
  styleUrl: './task-command.component.css',
})
export class TaskCommandComponent {
  taskDescription = '';
  jobs: JobDto[] = [];
  submitError = false;
  submitting = false;

  constructor(private readonly taskCommandService: TaskCommandService) {}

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
