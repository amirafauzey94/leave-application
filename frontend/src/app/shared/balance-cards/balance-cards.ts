import { Component, computed, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { LeaveBalance } from '../../core/models/leave.models';

@Component({
  imports: [MatIconModule],
  selector: 'app-balance-cards',
  styleUrl: './balance-cards.css',
  templateUrl: './balance-cards.html',
})
export class BalanceCards {
  balances = input.required<LeaveBalance[]>();

  annual = computed(() => this.balances().find((b) => b.leaveType === 'ANNUAL'));
  sick = computed(() => this.balances().find((b) => b.leaveType === 'SICK'));
  unpaid = computed(() => this.balances().find((b) => b.leaveType === 'UNPAID'));

  personal = input(false);
}
