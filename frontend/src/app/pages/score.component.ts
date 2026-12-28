import { Component, inject, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, errorMessage } from '../core/api.service';
import { AtsReport } from '../core/models';
import { ResumeStore } from '../core/resume-store.service';
import { AtsReportComponent } from '../shared/ats-report.component';
import { ResumeInputComponent } from '../shared/resume-input.component';

@Component({
  selector: 'app-score',
  imports: [FormsModule, ResumeInputComponent, AtsReportComponent],
  template: `
    <h1>ATS Score Checker</h1>
    <div class="grid-2">
      <div class="panel">
        <h3>1. Your resume</h3>
        <app-resume-input />
      </div>
      <div class="panel">
        <h3>2. Job description</h3>
        <textarea rows="14" placeholder="Paste the full job description here..." [(ngModel)]="jd"></textarea>
      </div>
    </div>
    <div class="actions">
      <button class="primary" (click)="run()" [disabled]="loading()">{{ loading() ? 'Analyzing...' : 'Check ATS Score' }}</button>
      @if (error()) { <span class="error">{{ error() }}</span> }
    </div>
    @if (report(); as r) {
      <div class="panel"><app-ats-report [report]="r" /></div>
    }
  `
})
export class ScoreComponent {
  private api = inject(ApiService);
  private store = inject(ResumeStore);
  input = viewChild.required(ResumeInputComponent);
  jd = '';
  loading = signal(false);
  error = signal('');
  report = signal<AtsReport | null>(null);

  run() {
    const src = this.input().source();
    if (!src) { this.error.set('Please upload or paste your resume.'); return; }
    this.error.set('');
    this.loading.set(true);
    const req = src.kind === 'file' ? this.api.scoreFile(src.file, this.jd)
      : src.kind === 'text' ? this.api.score({ resumeText: src.text, jobDescription: this.jd })
      : this.api.score({ resume: this.store.resume(), jobDescription: this.jd });
    req.subscribe({
      next: r => { this.report.set(r); this.loading.set(false); },
      error: e => { this.error.set(errorMessage(e)); this.loading.set(false); }
    });
  }
}
