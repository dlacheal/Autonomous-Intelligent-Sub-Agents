import { Component, ChangeDetectionStrategy, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { InterviewStateService } from '../../../../core/services/interview-state.service';

@Component({
  selector: 'app-suggested-answer',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './suggested-answer.component.html',
  styleUrl: './suggested-answer.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class SuggestedAnswerComponent {
  readonly state = inject(InterviewStateService);

  copyAnswer(): void {
    const text = this.state.currentSuggestedAnswer();
    if (text) {
      navigator.clipboard.writeText(text);
      this.state.addSystemLog('Respuesta sugerida copiada al portapapeles.');
    }
  }
}
