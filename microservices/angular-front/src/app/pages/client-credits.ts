import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { DatePipe, DecimalPipe } from '@angular/common';
import { API } from '../config';
import { errorText } from '../services/bank';

interface Credit {
  reference: string; amount: number; months: number; status: string;
  reason?: string; createdAt: string;
}
interface Notification { eventId: string; message: string; createdAt?: string; readAt?: string | null; }

@Component({
  selector: 'app-client-credits',
  imports: [FormsModule, DatePipe, DecimalPipe],
  template: `
    <h4>Request a credit</h4>
    <form class="row g-2 mb-3" (ngSubmit)="submit()">
      <div class="col-auto"><input class="form-control" type="number" min="1" name="a" placeholder="Amount" [(ngModel)]="amount" required></div>
      <div class="col-auto"><input class="form-control" type="number" min="1" name="m" placeholder="Months" [(ngModel)]="months" required></div>
      <div class="col-auto"><button class="btn btn-primary">Send request</button></div>
    </form>
    @if (message()) { <div class="alert alert-info">{{ message() }}</div> }

    <h5 class="mt-4">My requests</h5>
    <table class="table table-striped">
      <thead><tr><th>Reference</th><th>Amount</th><th>Months</th><th>Status</th><th>Reason</th><th>Date</th></tr></thead>
      <tbody>
        @for (c of credits(); track c.reference) {
          <tr>
            <td>{{ c.reference }}</td><td>{{ c.amount | number }}</td><td>{{ c.months }}</td>
            <td><span class="badge" [class]="badge(c.status)">{{ c.status }}</span></td>
            <td>{{ c.reason }}</td><td>{{ c.createdAt | date: 'short' }}</td>
          </tr>
        }
      </tbody>
    </table>

    <h5 class="mt-4">Notifications @if (unread()) { <span class="badge text-bg-primary">{{ unread() }}</span> }</h5>
    <ul class="list-group">
      @for (n of notifications(); track n.eventId) {
        <li class="list-group-item d-flex justify-content-between align-items-center" [class.fw-bold]="!n.readAt">
          <span>{{ n.message }} <small class="text-muted fw-normal">{{ n.createdAt | date: 'short' }}</small></span>
          @if (!n.readAt) { <button class="btn btn-link btn-sm" (click)="read(n)">Mark as read</button> }
        </li>
      }
      @empty { <li class="list-group-item text-muted">No notifications.</li> }
    </ul>

    <h5 class="mt-4">Telegram</h5>
    <button class="btn btn-outline-secondary btn-sm" (click)="telegramCode()">Get a Telegram link code</button>
    @if (code()) { <span class="ms-2">Send <code>/link {{ code() }}</code> to the bot (valid 5 minutes).</span> }`
})
export class ClientCredits {
  private http = inject(HttpClient);
  amount: number | null = null;
  months: number | null = null;
  credits = signal<Credit[]>([]);
  notifications = signal<Notification[]>([]);
  unread = computed(() => this.notifications().filter(n => !n.readAt).length);
  message = signal('');
  code = signal('');

  constructor() { this.refresh(); }

  refresh() {
    this.http.get<Credit[]>(`${API}/CREDIT-SERVICE/credits/mine`).subscribe({
      next: c => this.credits.set(c),
      error: e => this.message.set(errorText(e, 'Could not load your requests.'))
    });
    this.http.get<Notification[]>(`${API}/NOTIFICATION-SERVICE/notifications`).subscribe({
      next: n => this.notifications.set(n),
      error: e => this.message.set(errorText(e, 'Could not load your notifications.'))
    });
  }

  submit() {
    this.http.post<Credit>(`${API}/CREDIT-SERVICE/credits`, { amount: this.amount, months: this.months }).subscribe({
      next: c => { this.message.set(`Request saved. Reference: ${c.reference}`); this.amount = this.months = null; this.refresh(); },
      error: () => this.message.set('The request was refused. Check the amount and duration.')
    });
  }

  read(n: Notification) {
    this.http.put<Notification>(`${API}/NOTIFICATION-SERVICE/notifications/${n.eventId}/read`, {}).subscribe(updated =>
      this.notifications.update(list => list.map(x => x.eventId === updated.eventId ? updated : x)));
  }

  telegramCode() {
    this.http.post<{ code: string }>(`${API}/CREDIT-SERVICE/credits/telegram-code`, {})
      .subscribe({
        next: r => this.code.set(r.code),
        error: e => this.message.set(errorText(e, 'Could not get a Telegram code.'))
      });
  }

  badge(status: string) {
    return 'badge ' + (status === 'ACCEPTED' ? 'text-bg-success' : status === 'REJECTED' ? 'text-bg-danger' : 'text-bg-warning');
  }
}
