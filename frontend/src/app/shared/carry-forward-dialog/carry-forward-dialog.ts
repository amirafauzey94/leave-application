import { Component, computed, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { MatButtonModule } from '@angular/material/button';
import { MatDialogModule } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { LeaveService } from '../../core/leave.service';
import { CarryForwardResult } from '../../core/models/leave.models';

@Component({
  imports: [MatDialogModule, MatButtonModule, MatIconModule],
  selector: 'app-carry-forward-dialog',
  template: `
      @if (result(); as r) {
        <div class="head">
          <span class="badge ok"><mat-icon aria-hidden="true">check</mat-icon></span>
          <div>
            <h2 mat-dialog-title>Carry forward complete</h2>
            <p class="sub">From {{ fromYear() }} into {{ intoYear() }}</p>
          </div>
        </div>

        <mat-dialog-content>
          <div class="tiles">
            <div class="tile">
              <span class="num">{{ r.employeesProcessed }}</span>
              <span class="cap">Employees processed</span>
            </div>
            <div class="tile">
              <span class="num">5</span>
              <span class="cap">Max days carried each</span>
            </div>
            <div class="tile">
              <span class="num">31 Mar</span>
              <span class="cap">Carried days expire</span>
            </div>
          </div>
          <p class="plain">
            Running it again gives the same result. Employees see their carried days in their
            {{ intoYear() }} balance.
          </p>
        </mat-dialog-content>

        <mat-dialog-actions align="end">
          <button mat-flat-button mat-dialog-close cdkFocusInitial>Done</button>
        </mat-dialog-actions>
      } @else {
        <div class="head">
          <span class="badge"><mat-icon aria-hidden="true">event_repeat</mat-icon></span>
          <div>
            <h2 mat-dialog-title>Year-end carry forward</h2>
            <p class="sub">Move unused Annual leave into the new year.</p>
          </div>
        </div>

        <mat-dialog-content>
          <div class="years">
            <div class="field">
              <label for="from-year">Carry forward from</label>
              <select id="from-year" (change)="onYear($event)" [disabled]="busy()">
                @for (y of years; track y) {
                  <option [value]="y" [selected]="y === fromYear()">{{ y }}</option>
                }
              </select>
            </div>
            <mat-icon class="arrow" aria-hidden="true">arrow_forward</mat-icon>
            <div class="field">
              <span class="label">Into year</span>
              <div class="readonly">{{ intoYear() }}</div>
            </div>
          </div>

          <div class="box">
            <p class="box-title">How it works</p>
            <ul>
              <li>
                Up to <strong>5 unused Annual days</strong> are carried forward per employee.
                Anything above that is lost.
              </li>
              <li>Sick and Unpaid leave are <strong>not</strong> carried forward.</li>
              <li>
                Carried days are used first and <strong>expire on 31 March {{ intoYear() }}</strong
                >.
              </li>
            </ul>
          </div>

          <div class="warn">
            <mat-icon aria-hidden="true">info</mat-icon>
            <span>
              Applies to <strong>all active employees</strong>. Safe to run again: the carried days
              are reset to the new result, not added twice.
            </span>
          </div>

          @if (error()) {
            <p class="error" role="alert">{{ error() }}</p>
          }
        </mat-dialog-content>

        <mat-dialog-actions align="end">
          <button mat-stroked-button mat-dialog-close [disabled]="busy()">Cancel</button>
          <button mat-flat-button (click)="run()" [disabled]="busy()">
            {{ busy() ? 'Running...' : 'Run carry forward' }}
          </button>
        </mat-dialog-actions>
      }
    `,
    styles: `
        .head {
          display: flex;
          align-items: center;
          gap: 14px;
          padding: 24px 24px 0;
        }
        .head h2 {
          margin: 0;
          padding: 0;
        }
        .sub {
          margin: 2px 0 0;
          color: #5f5f66;
          font-size: 14px;
        }
        .badge {
          display: flex;
          align-items: center;
          justify-content: center;
          flex: none;
          width: 44px;
          height: 44px;
          border-radius: 12px;
          background: #fbe3ec;
          color: var(--mat-sys-primary, #b3003c);
        }
        .badge.ok {
          border-radius: 50%;
        }
        .years {
          display: flex;
          align-items: flex-end;
          gap: 14px;
          margin-bottom: 16px;
        }
        .field {
          flex: 1;
          display: flex;
          flex-direction: column;
          gap: 6px;
        }
        label,
        .label {
          font-size: 13px;
          font-weight: 600;
          color: #3d3a3c;
        }
        select,
        .readonly {
          height: 44px;
          box-sizing: border-box;
          padding: 0 12px;
          border: 1px solid #8e868a;
          border-radius: 10px;
          background: #fff;
          font: inherit;
          color: #1f1a1c;
        }
        .readonly {
          display: flex;
          align-items: center;
          border-color: #d4cdd0;
          background: #f4f0f2;
          color: #5f5f66;
        }
        .arrow {
          margin-bottom: 10px;
          color: #5f5f66;
        }
        .box {
          margin-bottom: 14px;
          padding: 14px 18px;
          border: 1px solid #e6dfe2;
          border-radius: 12px;
        }
        .box-title {
          margin: 0 0 8px;
          font-size: 12px;
          font-weight: 700;
          letter-spacing: 0.04em;
          text-transform: uppercase;
          color: var(--mat-sys-primary, #b3003c);
        }
        ul {
          margin: 0;
          padding-left: 20px;
          font-size: 14px;
          line-height: 1.5;
        }
        li + li {
          margin-top: 6px;
        }
        .warn {
          display: flex;
          align-items: flex-start;
          gap: 10px;
          padding: 12px 14px;
          border: 1px solid #f0d78c;
          border-radius: 12px;
          background: #fff8e1;
          color: #5c4300;
          font-size: 14px;
          line-height: 1.5;
        }
        .error {
          margin: 12px 0 0;
          color: #b3261e;
        }
        .tiles {
          display: flex;
          gap: 12px;
        }
        .tile {
          flex: 1;
          display: flex;
          flex-direction: column;
          gap: 2px;
          padding: 14px;
          border: 1px solid #e6dfe2;
          border-radius: 12px;
        }
        .num {
          font-size: 28px;
          font-weight: 700;
          color: var(--mat-sys-primary, #b3003c);
        }
        .cap {
          font-size: 13px;
          color: #5f5f66;
        }
        .plain {
          margin: 16px 0 0;
          font-size: 14px;
          color: #3d3a3c;
        }
      `,
})
export class CarryForwardDialog {
  private leaves = inject(LeaveService);

  private currentYear = new Date().getFullYear();
  years = [this.currentYear, this.currentYear - 1];

  fromYear = signal(this.currentYear);
  intoYear = computed(() => this.fromYear() + 1);

  busy = signal(false);
  error = signal<string | null>(null);
  result = signal<CarryForwardResult | null>(null);

  onYear(e: Event) {
    this.fromYear.set(Number((e.target as HTMLSelectElement).value));
  }

  run() {
    this.busy.set(true);
    this.error.set(null);
    this.leaves.runCarryForward(this.fromYear()).subscribe({
      next: (r) => {
        this.result.set(r);
        this.busy.set(false);
      },
      error: (e: HttpErrorResponse) => {
        this.busy.set(false);
        this.error.set(e.error?.message ?? 'Could not run carry forward. Please try again.');
      },
    });
  }
  }
