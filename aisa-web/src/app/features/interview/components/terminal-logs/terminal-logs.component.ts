import { Component, ChangeDetectionStrategy, inject, ElementRef, ViewChild, effect } from '@angular/core';
import { CommonModule } from '@angular/common';
import { InterviewStateService } from '../../../../core/services/interview-state.service';

@Component({
  selector: 'app-terminal-logs',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './terminal-logs.component.html',
  styleUrl: './terminal-logs.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class TerminalLogsComponent {
  readonly state = inject(InterviewStateService);
  
  @ViewChild('consoleBody') private consoleBody!: ElementRef;

  constructor() {
    // Automatically scroll to the bottom when new logs arrive
    effect(() => {
      // Access the logs signal to trigger reactivity
      this.state.logs();
      this.scrollToBottom();
    });
  }

  private scrollToBottom(): void {
    setTimeout(() => {
      try {
        if (this.consoleBody) {
          const element = this.consoleBody.nativeElement;
          element.scrollTop = element.scrollHeight;
        }
      } catch (err) {
        // Safe catch if element is not bound yet
      }
    }, 50);
  }

  clearLogs(): void {
    this.state.logs.set([]);
    this.state.addSystemLog('Historial de consola borrado.');
  }
}
