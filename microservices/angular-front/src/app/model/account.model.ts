export interface Customer { id: number; name: string; email: string; }

export interface Account {
  id: string; createdAt: string; balance: number; type: string; customerId: number;
  customer?: Customer | null;
}

export interface Operation {
  id: number; type: 'CREDIT' | 'DEBIT'; amount: number; balanceAfter: number;
  description?: string; createdAt: string;
}
