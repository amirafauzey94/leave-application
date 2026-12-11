import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';

export interface MessageDialogData {
  title: string;
  message: string;
  variant?: 'error' | 'success';
}

@Component({
  imports: [MatDialogModule, MatButtonModule, MatIconModule],
  selector: 'app-message-dialog',
  template: `
      <h2 mat-dialog-title class="title" [class.success]="isSuccess">
        <mat-icon aria-hidden="true">{{ isSuccess ? 'check_circle' : 'error' }}</mat-icon>
        {{ data.title }}
      </h2>
      <mat-dialog-content>{{ data.message }}</mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-flat-button mat-dialog-close cdkFocusInitial>OK</button>
      </mat-dialog-actions>
    `,
    styles: `
      .title {
        display: flex;
        align-items: center;
        gap: 8px;
      }
      .title mat-icon {
        color: #b3261e;
      }
      .title.success mat-icon {
        color: #1b7f3b;
      }
    `,
})
export class MessageDialog {
  data = inject<MessageDialogData>(MAT_DIALOG_DATA);

    get isSuccess(): boolean {
      return this.data.variant === 'success';
    }
  }
