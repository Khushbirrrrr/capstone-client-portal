import { Component, OnInit, inject } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { StudentAllocation } from '../../models/matching.model';
import { Auth } from '../../services/auth';

@Component({ selector: 'app-student-dashboard', standalone: true, imports: [RouterLink],
  templateUrl: './student-dashboard.html', styleUrl: './student-dashboard.scss' })
export class StudentDashboard implements OnInit {
  private http = inject(HttpClient);
  allocation: StudentAllocation | null = null;
  allocationError = false;
  ngOnInit(): void {
    this.http.get<StudentAllocation>('/api/student/allocation').subscribe({
      next: allocation => this.allocation = allocation,
      error: () => this.allocationError = true
    });
  }
  private auth = inject(Auth);
  private router = inject(Router);
  logout(): void { this.auth.logout().subscribe({ next: () => void this.router.navigate(['/login']) }); }
}
