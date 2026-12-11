import { Component, input  } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { ManagerSummary } from '../../core/models/leave.models';

@Component({
  imports: [MatIconModule],
  selector: 'app-team-overview',
  template: `
      <section class="card" aria-label="Team leave overview">
        <header>
          <mat-icon aria-hidden="true">groups</mat-icon>
          <h2>TEAM LEAVE OVERVIEW</h2>
        </header>
        <div class="stats">
          <div class="stat">
            <span class="label">Pending Approval</span>
            <span class="value pending">
              {{ summary().pendingReview }}
              {{ summary().pendingReview === 1 ? 'request' : 'requests' }}
            </span>
          </div>
          <div class="stat">
            <span class="label">Approved (This Month)</span>
            <span class="value">{{ summary().approvedThisMonth }} staff</span>
          </div>
          <div class="stat">
            <span class="label">On Leave Today</span>
            <span class="value">{{ summary().onLeaveToday }} staff</span>
          </div>
        </div>
      </section>
    `,
    styles: `
      :host {
        display: block;
      }
      .card {
        height: 100%;
        box-sizing: border-box;
        padding: 20px;
        background: #fff;
        border: 1px solid #e6dfe2;
        border-radius: 14px;
      }
      header {
        display: flex;
        align-items: center;
        gap: 10px;
        padding-bottom: 12px;
        margin-bottom: 16px;
        border-bottom: 1px solid #eee6e9;
        color: var(--mat-sys-primary, #b3003c);
      }
      h2 {
        margin: 0;
        font-size: 16px;
        font-weight: 700;
        color: #1f1a1c;
      }
      .stats {
        display: grid;
        grid-template-columns: repeat(3, 1fr);
        text-align: center;
      }
      .stat {
        display: flex;
        flex-direction: column;
        gap: 4px;
        padding: 0 8px;
      }
      .stat + .stat {
        border-left: 1px solid #eee6e9;
      }
      .label {
        font-size: 13px;
        color: #5f5f66;
      }
      .value {
        font-size: 18px;
        font-weight: 700;
      }
      .pending {
        color: #a35f00;
      }
    `,
})
export class TeamOverview {
  summary = input.required<ManagerSummary>();
}
