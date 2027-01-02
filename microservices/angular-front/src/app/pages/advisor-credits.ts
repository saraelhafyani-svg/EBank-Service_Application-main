import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { DatePipe, DecimalPipe } from '@angular/common';
import { API } from '../config';
import { errorText } from '../services/bank';

interface Credit {
  reference: string; clientId: string; amount: number; months: number;
  status: string; reason?: string; createdAt: string;
}
interface Stats { pending: number; accepted: number; rejected: number; averageDecisionSeconds: number; }

@Component({
  selector: 'app-advisor-credits',
  imports: [FormsModule, DatePipe, DecimalPipe],
  template: `
    <h4>Credit statistics</h4>
    <form class="row g-2 mb-3" (ngSubmit)="loadStats()">
      <div class="col-auto"><input class="form-control" type="date" name="f" [(ngModel)]="from"></div>
      <div class="col-auto"><input class="form-control" type="date" name="t" [(ngModel)]="to"></div>
      <div class="col-auto"><button class="btn btn-outline-primary">Apply</button></div>
    </form>
    @if (stats(); as s) {
      <div class="row text-center mb-4">
        <div class="col"><div class="card p-2"><div class="h4">{{ s.pending }}</div>Pending</div></div>
        <div class="col"><div class="card p-2"><div class="h4">{{ s.accepted }}</div>Accepted</div></div>
        <div class="col"><div class="card p-2"><div class="h4">{{ s.rejected }}</div>Rejected</div></div>
        <div class="col"><div class="card p-2"><div class="h4">{{ s.averageDecisionSeconds | number: '1.0-0' }} s</div>Average decision time</div></div>
      </div>
    }
    @if (message()) { <div class="alert alert-info">{{ message() }}</div> }

    <h4>Credit requests</h4>
    <table class="table table-striped align-middle">
      <thead><tr><th>Reference</th><th>Client</th><th>Amount</th><th>Months</th><th>Date</th><th>Status</th><th></th></tr></thead>
      <tbody>
        @for (c of credits(); track c.reference) {
          <tr>
            <td>{{ c.reference }}</td><td class="small">{{ c.clientId }}</td>
            <td>{{ c.amount | number }}</td><td>{{ c.months }}</td><td>{{ c.createdAt | date: 'short' }}</td>
            <td>{{ c.status }}<div class="small text-muted">{{ c.reason }}</div></td>
            <td style="min-width: 280px">
              @if (c.status === 'PENDING') {
                <input class="form-control form-control-sm mb-1" placeholder="Reason (required)" [ngModel]="reasons[c.reference]" (ngModelChange)="reasons[c.reference] = $event">
                <button class="btn btn-success btn-sm me-1" (click)="decide(c, true)">Accept</button>
                <button class="btn btn-danger btn-sm" (click)="decide(c, false)">Reject</button>
              }
            </td>
          </tr>
        }
      </tbody>
    </table>`
})
export class AdvisorCredits {
  private http = inject(HttpClient);
  credits = signal<Credit[]>([]);
  stats = signal<Stats | null>(null);
  message = signal('');
  reasons: Record<string, string> = {};
  from = '';
  to = '';

  constructor() { this.refresh(); }

  refresh() {
    this.http.get<Credit[]>(`${API}/CREDIT-SERVICE/credits`).subscribe({
      next: c => this.credits.set(c),
      error: e => this.message.set(errorText(e, 'Could not load the credit requests.'))
    });
    this.loadStats();
  }

  loadStats() {
    const params: Record<string, string> = {};
    if (this.from) params['from'] = this.from;
    if (this.to) params['to'] = this.to;
    this.http.get<Stats>(`${API}/CREDIT-SERVICE/credits/stats`, { params }).subscribe({
      next: s => this.stats.set(s),
      error: e => this.message.set(errorText(e, 'Could not load the statistics.'))
    });
  }

  decide(c: Credit, accepted: boolean) {
    const reason = (this.reasons[c.reference] ?? '').trim();
    if (!reason) { this.message.set('A reason is required.'); return; }
    this.http.put(`${API}/CREDIT-SERVICE/credits/${c.reference}/decision`, { accepted, reason }).subscribe({
      next: () => { this.message.set(`${c.reference} updated.`); this.refresh(); },
      error: () => this.message.set('The decision could not be saved (already processed?).')
    });
  }
}
