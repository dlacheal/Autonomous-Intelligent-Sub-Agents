import { Component, ChangeDetectionStrategy, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { InterviewStateService } from '../../../../core/services/interview-state.service';
import { SessionService } from '../../../../core/services/session.service';

@Component({
  selector: 'app-connection-panel',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './connection-panel.component.html',
  styleUrl: './connection-panel.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class ConnectionPanelComponent {
  readonly state = inject(InterviewStateService);
  readonly session = inject(SessionService);

  copySessionId(): void {
    const id = this.session.getSessionId();
    if (id) {
      navigator.clipboard.writeText(id);
      this.state.addSystemLog('SessionID copiado al portapapeles.');
    }
  }

  regenerateSession(): void {
    this.state.resetSession();
  }

  updateSessionId(newId: string): void {
    this.state.updateSessionId(newId);
  }
}
