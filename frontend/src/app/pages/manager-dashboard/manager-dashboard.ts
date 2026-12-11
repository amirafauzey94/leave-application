import { Component, inject, signal } from '@angular/core';
import { MatTabsModule } from '@angular/material/tabs';
import { LeaveService } from '../../core/leave.service';
import { LeaveBalance, ManagerSummary } from '../../core/models/leave.models';
import { AppHeader } from '../../shared/app-header/app-header';
import { BalanceCards } from '../../shared/balance-cards/balance-cards';
import { LeaveHistory } from '../../shared/leave-history/leave-history';
import { TeamOverview } from '../../shared/team-overview/team-overview';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { CarryForwardDialog } from '../../shared/carry-forward-dialog/carry-forward-dialog';

@Component({
  selector: 'app-manager-dashboard',
  imports: [
    MatTabsModule,
    AppHeader,
    BalanceCards,
    LeaveHistory,
    TeamOverview,
    MatButtonModule,
    MatIconModule
    ],
  templateUrl: './manager-dashboard.html',
  styleUrl: './manager-dashboard.css',
})
export class ManagerDashboard {
  private leaves = inject(LeaveService);
  balances = signal<LeaveBalance[]>([]);
  summary = signal<ManagerSummary | null>(null);

  constructor() {
    this.leaves.getBalances().subscribe((b) => this.balances.set(b));
    this.leaves.getManagerSummary().subscribe((s) => this.summary.set(s));
  }

  private dialog = inject(MatDialog);

  openCarryForward() {
    this.dialog.open(CarryForwardDialog, { width: '560px', maxWidth: '95vw' });
  }
}
