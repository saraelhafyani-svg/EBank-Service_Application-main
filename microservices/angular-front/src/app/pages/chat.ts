import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { AGENT } from '../config';

interface Line { from: 'me' | 'bot'; text: string; }

@Component({
  selector: 'app-chat',
  imports: [FormsModule],
  template: `
    <h4>E-Bank assistant</h4>
    <div class="border rounded p-3 mb-3" style="min-height: 240px">
      @for (l of lines(); track $index) {
        <div class="mb-2" [class.text-end]="l.from === 'me'">
          <span class="d-inline-block rounded px-3 py-2 pre" [class]="l.from === 'me' ? 'bg-primary text-white' : 'bg-light'">{{ l.text }}</span>
        </div>
      }
      @if (busy()) { <div class="text-muted">...</div> }
    </div>
    <form class="d-flex gap-2" (ngSubmit)="send()">
      <input class="form-control" name="q" placeholder="Ask about customers or accounts" [(ngModel)]="question" required>
      <button class="btn btn-primary" [disabled]="busy()">Send</button>
    </form>`
})
export class Chat {
  private http = inject(HttpClient);
  question = '';
  lines = signal<Line[]>([]);
  busy = signal(false);

  send() {
    const q = this.question.trim();
    if (!q) return;
    this.lines.update(l => [...l, { from: 'me', text: q }]);
    this.question = '';
    this.busy.set(true);
    this.http.get(`${AGENT}/chat`, { params: { question: q }, responseType: 'text' }).subscribe({
      next: r => { this.lines.update(l => [...l, { from: 'bot', text: r }]); this.busy.set(false); },
      error: () => { this.lines.update(l => [...l, { from: 'bot', text: 'The assistant is not available.' }]); this.busy.set(false); }
    });
  }
}
