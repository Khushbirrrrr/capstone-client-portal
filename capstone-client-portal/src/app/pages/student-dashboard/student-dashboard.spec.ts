import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { StudentDashboard } from './student-dashboard';

describe('StudentDashboard', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [StudentDashboard], providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();
  });
  it('creates the page', () => {
    const fixture = TestBed.createComponent(StudentDashboard);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne('/api/student/allocation').flush({status:'PENDING', term:'Fall 2026', groupName:null, projectTitle:null, members:[], publishedAt:null});
    expect(fixture.componentInstance).toBeTruthy();
  });
  it('shows the published assignment returned for the current student', () => {
    const fixture = TestBed.createComponent(StudentDashboard);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('/api/student/allocation').flush({status:'PUBLISHED', term:'Fall 2026', groupName:'Group A', projectTitle:'Project A', members:['student1'], publishedAt:'2026-12-02T00:00:00Z'});
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Project A');
    expect(fixture.nativeElement.textContent).toContain('Group A');
    http.verify();
  });
});
