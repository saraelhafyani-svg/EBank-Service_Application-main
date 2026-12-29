import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Customer } from '../model/account.model';
import { BankService, errorText } from '../services/bank';

@Component({
  selector: 'app-customers',
  imports: [FormsModule],
  template: `
    <h4>Customers</h4>
    @if (error()) { <div class="alert alert-danger" role="alert">{{ error() }}</div> }
    @if (message()) { <div class="alert alert-success" role="status">{{ message() }}</div> }
    <form class="row g-2 mb-3" (ngSubmit)="save()">
      <div class="col-md-4"><input class="form-control" name="name" placeholder="Name" aria-label="Name" [(ngModel)]="name" required></div>
      <div class="col-md-4"><input class="form-control" type="email" name="email" placeholder="Email" aria-label="Email" [(ngModel)]="email" required></div>
      <div class="col-auto">
        <button class="btn btn-primary" [disabled]="!name.trim() || !email.trim()">{{ editing() === null ? 'Add' : 'Save' }}</button>
        @if (editing() !== null) { <button type="button" class="btn btn-link" (click)="reset()">Cancel</button> }
      </div>
    </form>
    <div class="table-responsive">
      <table class="table table-striped align-middle">
        <thead><tr><th>ID</th><th>Name</th><th>Email</th><th></th></tr></thead>
        <tbody>
          @for (c of customers(); track c.id) {
            <tr>
              <td>{{ c.id }}</td><td>{{ c.name }}</td><td>{{ c.email }}</td>
              <td class="text-end text-nowrap">
                <button class="btn btn-outline-success btn-sm me-1" (click)="openAccount(c)">New account</button>
                <button class="btn btn-outline-primary btn-sm me-1" (click)="edit(c)">Edit</button>
                <button class="btn btn-outline-danger btn-sm" (click)="remove(c)">Delete</button>
              </td>
            </tr>
          } @empty { <tr><td colspan="4" class="text-muted">No customers.</td></tr> }
        </tbody>
      </table>
    </div>
    @if (accountFor(); as c) {
      <h5>New account for {{ c.name }}</h5>
      <form class="row g-2" (ngSubmit)="createAccount(c)">
        <div class="col-md-3">
          <select class="form-select" name="type" aria-label="Account type" [(ngModel)]="type">
            <option value="CURRENT-ACCOUNT">Current account</option>
            <option value="SAVING-ACCOUNT">Saving account</option>
          </select>
        </div>
        <div class="col-md-3"><input class="form-control" type="number" min="0" step="0.01" name="balance" aria-label="Initial balance" [(ngModel)]="balance"></div>
        <div class="col-auto"><button class="btn btn-primary">Open account</button></div>
      </form>
    }`
})
export class Customers {
  private bank = inject(BankService);
  customers = signal<Customer[]>([]);
  editing = signal<number | null>(null);
  accountFor = signal<Customer | null>(null);
  message = signal('');
  error = signal('');
  name = '';
  email = '';
  type = 'CURRENT-ACCOUNT';
  balance = 0;

  constructor() { this.refresh(); }

  refresh() {
    this.bank.customers().subscribe({
      next: list => this.customers.set(list),
      error: e => this.failed(e, 'Could not load customers.')
    });
  }

  edit(c: Customer) {
    this.editing.set(c.id);
    this.name = c.name;
    this.email = c.email;
  }

  reset() {
    this.editing.set(null);
    this.name = this.email = '';
  }

  save() {
    this.bank.saveCustomer(this.editing(), this.name.trim(), this.email.trim()).subscribe({
      next: c => { this.done(`${c.name} saved.`); this.reset(); },
      error: e => this.failed(e, 'The customer could not be saved.')
    });
  }

  remove(c: Customer) {
    if (!confirm(`Delete ${c.name}?`)) return;
    this.bank.deleteCustomer(c.id).subscribe({
      next: () => this.done(`${c.name} deleted.`),
      error: e => this.failed(e, 'The customer could not be deleted.')
    });
  }

  openAccount(c: Customer) {
    this.accountFor.set(c);
    this.balance = 0;
  }

  createAccount(c: Customer) {
    this.bank.openAccount(this.type, this.balance ?? 0, c.id).subscribe({
      next: () => { this.done(`Account opened for ${c.name}.`); this.accountFor.set(null); },
      error: e => this.failed(e, 'The account could not be opened.')
    });
  }

  private done(text: string) {
    this.error.set('');
    this.message.set(text);
    this.refresh();
  }

  private failed(e: unknown, fallback: string) {
    this.message.set('');
    this.error.set(errorText(e, fallback));
  }
}
