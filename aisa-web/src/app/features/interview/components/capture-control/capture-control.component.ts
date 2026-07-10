import { Component, ChangeDetectionStrategy, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { InterviewStateService } from '../../../../core/services/interview-state.service';
import { AudioCaptureService } from '../../../../core/services/audio-capture.service';

@Component({
  selector: 'app-capture-control',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './capture-control.component.html',
  styleUrl: './capture-control.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class CaptureControlComponent {
  readonly state = inject(InterviewStateService);
  readonly audio = inject(AudioCaptureService);
  manualQuestionText = '';

  onMicClick(): void {
    this.state.toggleCapture();
  }

  onSendManual(): void {
    const text = this.manualQuestionText.trim();
    if (text) {
      this.state.submitManualQuestion(text);
      this.manualQuestionText = '';
    }
  }
}
