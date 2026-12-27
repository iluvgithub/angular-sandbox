import { CommonModule } from '@angular/common';
import { Component } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { TaskCommandService } from './task-command.service';

@Component({
  selector: 'app-task-command',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './task-command.component.html',
  styleUrl: './task-command.component.css',
})
export class TaskCommandComponent {
  taskDescription = '';
  taskStatus: 'OK' | 'KO' | null = null;
  submitting = false;

  constructor(private readonly taskCommandService: TaskCommandService) {}

  submitTask(): void {
    this.submitting = true;
    this.taskStatus = null;

    this.taskCommandService.submitTask(this.taskDescription).subscribe({
      next: () => {
        this.taskStatus = 'OK';
        this.submitting = false;
      },
      error: () => {
        this.taskStatus = 'KO';
        this.submitting = false;
      },
    });
  }
}
