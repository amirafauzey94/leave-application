import { ComponentFixture, TestBed } from '@angular/core/testing';
import { CarryForwardDialog } from './carry-forward-dialog';

describe('CarryForwardDialog', () => {
  let component: CarryForwardDialog;
  let fixture: ComponentFixture<CarryForwardDialog>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CarryForwardDialog],
    }).compileComponents();

    fixture = TestBed.createComponent(CarryForwardDialog);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
