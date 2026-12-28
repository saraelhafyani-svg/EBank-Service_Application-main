import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DatePipe, DecimalPipe } from '@angular/common';
import { Auth } from '../auth';
import { Account, Operation } from '../model/account.model';
import { BankService, errorText } from '../services/bank';

@Component({
  selector: 'app-accounts',
  imports: [FormsModule, DatePipe, DecimalPipe],
  template: `
    <h4>{{ auth.hasRole('ADVISOR') ? 'Accounts' : 'My accounts' }}</h4>
    @if (error()) { <div class="alert alert-danger" role="alert">{{ error() }}</div> }
    <input class="form-control mb-3" type="search" placeholder="Search by ID, type or customer"
           aria-label="Search accounts" [ngModel]="search()" (ngModelChange)="search.set($event)">
    <div class="table-responsive">
      <table class="table table-striped align-middle">
        <thead><tr><th>ID</th><th>Type</th><th class="text-end">Balance</th><th>Created</th><th>Customer</th><th></th></tr></thead>
        <tbody>
          @for (a of visible(); track a.id) {
            <tr>
              <td class="small">{{ a.id }}</td><td>{{ a.type }}</td>
              <td class="text-end">{{ a.balance | number: '1.2-2' }}</td>
              <td>{{ a.createdAt | date: 'medium' }}</td>
              <td>{{ a.customer?.name ?? 'Not available' }}</td>
              <td><button class="btn btn-outline-primary btn-sm" (click)="select(a)">Details</button></td>
            </tr>
          } @empty { <tr><td colspan="6" class="text-muted">No accounts.</td></tr> }
        </tbody>
      </table>
    </div>

    @if (selected(); as account) {
      <h5 class="mt-4">History of {{ account.id }}</h5>
      <div class="table-responsive">
        <table class="table table-sm">
          <thead><tr><th>Date</th><th>Description</th><th class="text-end">Amount</th><th class="text-end">Balance</th></tr></thead>
          <tbody>
            @for (o of operations(); track o.id) {
              <tr>
                <td>{{ o.createdAt | date: 'short' }}</td><td>{{ o.description }}</td>
                <td class="text-end" [class.text-success]="o.type === 'CREDIT'" [class.text-danger]="o.type === 'DEBIT'">
                  {{ o.type === 'CREDIT' ? '+' : '-' }}{{ o.amount | number: '1.2-2' }}</td>
                <td class="text-end">{{ o.balanceAfter | number: '1.2-2' }}</td>
              </tr>
            } @empty { <tr><td colspan="4" class="text-muted">No operations yet.</td></tr> }
          </tbody>
        </table>
      </div>
    }`
})
export class Accounts {
  auth = inject(Auth);
  private bank = inject(BankService);
  accounts = signal<Account[]>([]);
  selected = signal<Account | null>(null);
  operations = signal<Operation[]>([]);
  search = signal('');
  error = signal('');
  visible = computed(() => {
    const text = this.search().trim().toLowerCase();
    return this.accounts().filter(a =>
      [a.id, a.type, a.customer?.name ?? ''].some(value => value.toLowerCase().includes(text)));
  });

  constructor() { this.refresh(); }

  refresh() {
    this.bank.accounts().subscribe({
      next: list => {
        this.accounts.set(list);
        const current = list.find(a => a.id === this.selected()?.id);
        if (current) this.select(current);
      },
      error: e => this.error.set(errorText(e, 'Could not load accounts.'))
    });
  }

  select(account: Account) {
    this.selected.set(account);
    this.operations.set([]);
    this.bank.operations(account.id).subscribe({
      next: list => this.operations.set(list),
      error: e => this.error.set(errorText(e, 'Could not load the history.'))
    });
  }
}
