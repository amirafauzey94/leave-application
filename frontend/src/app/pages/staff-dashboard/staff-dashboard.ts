import { Component, inject, signal } from '@angular/core';
import { LeaveService } from '../../core/leave.service';
import { LeaveBalance } from '../../core/models/leave.models';
import { AppHeader } from '../../shared/app-header/app-header';
import { BalanceCards } from '../../shared/balance-cards/balance-cards';
import { LeaveHistory } from '../../shared/leave-history/leave-history';

@Component({
  selector: 'app-staff-dashboard',
  imports: [AppHeader, BalanceCards, LeaveHistory],
  templateUrl: './staff-dashboard.html',
  styleUrl: './staff-dashboard.css',
})
export class StaffDashboard {
  private leaves = inject(LeaveService);
  balances = signal<LeaveBalance[]>([]);

  constructor() {
    this.leaves.getBalances().subscribe((b) => this.balances.set(b));
  }
}
