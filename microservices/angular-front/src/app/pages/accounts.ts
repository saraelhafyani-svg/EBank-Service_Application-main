import { Component, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { DatePipe, DecimalPipe } from '@angular/common';
import { API } from '../config';

interface Account {
  id: string; createdAt: string; balance: number; type: string; customerId: number;
  customer?: { id: number; name: string; email: string };
}

@Component({
  selector: 'app-accounts',
  imports: [DatePipe, DecimalPipe],
  template: `
    <h4>Accounts</h4>
    @if (error()) { <div class="alert alert-danger">{{ error() }}</div> }
    <table class="table table-striped">
      <thead><tr><th>ID</th><th>Type</th><th>Balance</th><th>Created</th><th>Customer</th></tr></thead>
      <tbody>
        @for (a of accounts(); track a.id) {
          <tr>
            <td>{{ a.id }}</td><td>{{ a.type }}</td>
            <td>{{ a.balance | number: '1.2-2' }}</td>
            <td>{{ a.createdAt | date: 'medium' }}</td>
            <td>{{ a.customer?.name ?? 'Not available' }}</td>
          </tr>
        }
      </tbody>
    </table>`
})
export class Accounts {
  accounts = signal<Account[]>([]);
  error = signal('');

  constructor() {
    inject(HttpClient).get<Account[]>(`${API}/EBANK-SERVICE/accounts`).subscribe({
      next: a => this.accounts.set(a),
      error: () => this.error.set('Could not load accounts.')
    });
  }
}
