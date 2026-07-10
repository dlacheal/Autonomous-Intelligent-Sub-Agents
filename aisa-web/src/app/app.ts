import { Component, ChangeDetectionStrategy } from '@angular/core';
import { ConnectionPanelComponent } from './features/interview/components/connection-panel/connection-panel.component';
import { CaptureControlComponent } from './features/interview/components/capture-control/capture-control.component';
import { BilingualPanelComponent } from './features/interview/components/bilingual-panel/bilingual-panel.component';
import { SuggestedAnswerComponent } from './features/interview/components/suggested-answer/suggested-answer.component';
import { TerminalLogsComponent } from './features/interview/components/terminal-logs/terminal-logs.component';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [
    ConnectionPanelComponent,
    CaptureControlComponent,
    BilingualPanelComponent,
    SuggestedAnswerComponent,
    TerminalLogsComponent
  ],
  templateUrl: './app.html',
  styleUrl: './app.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class App {}
