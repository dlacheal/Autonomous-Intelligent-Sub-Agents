import { Component, ChangeDetectionStrategy, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { InterviewStateService } from '../../../../core/services/interview-state.service';

@Component({
  selector: 'app-bilingual-panel',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './bilingual-panel.component.html',
  styleUrl: './bilingual-panel.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class BilingualPanelComponent {
  readonly state = inject(InterviewStateService);
}
