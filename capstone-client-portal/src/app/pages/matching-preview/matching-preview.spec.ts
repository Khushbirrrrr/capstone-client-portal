import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { MatchingPreviewPage } from './matching-preview';
import { AdminService } from '../../services/admin';
import { MatchingService } from '../../services/matching';
import { FinalAllocation, AllocationSummary } from '../../models/matching.model';

describe('MatchingPreviewPage', () => {
  const summary: AllocationSummary = {
    students: 2, groups: 1, approvedProjects: 4,
    confirmedGroups: 1, unconfirmedGroups: 0, published: false
  };
  const row: FinalAllocation = {
    groupId: 11, groupName: 'Example Alpha', projectId: 22, projectTitle: 'Example project',
    previousProjectId: 23, reason: 'Better fit', confirmedBy: 'test-faculty',
    confirmedAt: '2026-12-02T20:54:44Z'
  };
  let matching: jasmine.SpyObj<MatchingService>;
  beforeEach(async () => {
    matching = jasmine.createSpyObj<MatchingService>('MatchingService', ['summary', 'final', 'confirm', 'publish']);
    matching.summary.and.returnValue(of(summary));
    matching.final.and.returnValue(of([row]));
    await TestBed.configureTestingModule({
      imports: [MatchingPreviewPage],
      providers: [provideRouter([]), {provide: AdminService, useValue: {getTerms: () => of([{id: 1, name: 'Example term', active: true}])}},
        {provide: MatchingService, useValue: matching}]
    }).compileComponents();
  });

  it('shows grouped metrics and release status', () => {
    const fixture = TestBed.createComponent(MatchingPreviewPage);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelectorAll('.summary-grid > div').length).toBe(4);
    expect(element.querySelector('.release-status')?.textContent).toContain('Not published');
  });

  it('filters override history case-insensitively and shows no-match state', () => {
    const fixture = TestBed.createComponent(MatchingPreviewPage);
    fixture.detectChanges();
    const page = fixture.componentInstance;
    page.viewFinal();
    page.historyGroup = '  ALPHA ';
    fixture.detectChanges();
    expect(page.historyRows.length).toBe(1);
    page.historyGroup = 'not-found';
    fixture.detectChanges();
    expect(page.historyRows.length).toBe(0);
    expect((fixture.nativeElement as HTMLElement).querySelector('.empty-history')?.textContent).toContain('No confirmed overrides match this filter.');
    page.historyGroup = '';
    expect(page.historyRows.length).toBe(1);
  });

  it('removes a rejected confirmation message when a retry succeeds', () => {
    const fixture = TestBed.createComponent(MatchingPreviewPage);
    fixture.detectChanges();
    const page = fixture.componentInstance;
    page.result = {termId: 1, term: 'Example term', recommendations: []};
    page.choices = [{groupId: 11, projectId: 22, reason: 'Better fit'}];
    spyOn(window, 'confirm').and.returnValue(true);
    matching.confirm.and.returnValue(throwError(() => new Error('rejected')));
    page.confirm();
    expect(page.errorMessage).toContain('Confirmation rejected');
    matching.confirm.and.returnValue(of([row]));
    page.confirm();
    fixture.detectChanges();
    expect(page.errorMessage).toBe('');
    expect(page.successMessage).toContain('confirmed and saved');
    expect(page.finalRows).toEqual([row]);
  });
});
