import { Component, inject, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { Observable, map, of, switchMap } from 'rxjs';
import { ApiService, errorMessage } from '../core/api.service';
import { AtsReport, Resume, TailorResponse, normalizeResume } from '../core/models';
import { ResumeStore } from '../core/resume-store.service';
import { AtsReportComponent } from '../shared/ats-report.component';
import { ResumeInputComponent } from '../shared/resume-input.component';
import { ResumePreviewComponent } from '../shared/resume-preview.component';

@Component({
  selector: 'app-tailor',
  imports: [FormsModule, ResumeInputComponent, AtsReportComponent, ResumePreviewComponent],
  template: `
    <h1>Tailor Resume to a Job</h1>
    <div class="grid-2">
      <div class="panel">
        <h3>1. Your resume</h3>
        <app-resume-input (changed)="reset()" />
      </div>
      <div class="panel">
        <h3>2. Job description</h3>
        <input placeholder="Target job title (optional, auto-detected)" [(ngModel)]="targetTitle" />
        <textarea rows="12" placeholder="Paste the full job description here..." [(ngModel)]="jd" (ngModelChange)="reset()"></textarea>
      </div>
    </div>
    <div class="actions">
      <button class="primary" (click)="analyze()" [disabled]="loading()">{{ loading() && !before() ? 'Analyzing...' : '3. Analyze gaps' }}</button>
      @if (error()) { <span class="error">{{ error() }}</span> }
    </div>

    @if (before(); as b) {
      <div class="panel">
        <h3>4. Confirm the skills you actually have</h3>
        @if (b.missingSkills.length) {
          <p class="muted">These skills appear in the job description but not in your resume. Tick only the ones you genuinely have - they will be added to your Skills section.</p>
          <div class="checks">
            @for (s of b.missingSkills; track s) {
              <label class="check"><input type="checkbox" [checked]="confirmed().has(s)" (change)="toggle(s)" /> {{ s }}</label>
            }
          </div>
        } @else {
          <p class="muted">Great - your resume already covers all detected hard skills.</p>
        }
        <div class="actions">
          <button class="primary" (click)="tailor()" [disabled]="loading()">{{ loading() ? 'Tailoring...' : 'Tailor my resume' }}</button>
        </div>
      </div>
    }

    @if (result(); as t) {
      <div class="grid-2">
        <div class="panel"><app-ats-report [report]="t.before" label="Before" [compact]="true" /></div>
        <div class="panel"><app-ats-report [report]="t.after" label="After tailoring" [compact]="true" /></div>
      </div>
      <div class="panel">
        <h3>What changed {{ t.aiUsed ? '(AI-assisted)' : '' }}</h3>
        <ul class="changes">@for (c of t.changes; track $index) { <li>{{ c }}</li> }</ul>
        <div class="actions">
          <button class="primary" (click)="download(t.resume, 'pdf')">Download PDF</button>
          <button (click)="download(t.resume, 'docx')">Download DOCX</button>
          <button (click)="edit(t.resume)">Edit in Builder</button>
        </div>
      </div>
      <div class="grid-2">
        <div class="panel"><app-ats-report [report]="t.after" label="Remaining gaps" /></div>
        <div class="preview-wrap"><app-resume-preview [resume]="t.resume" /></div>
      </div>
    }
  `
})
export class TailorComponent {
  private api = inject(ApiService);
  private store = inject(ResumeStore);
  private router = inject(Router);
  input = viewChild.required(ResumeInputComponent);
  jd = '';
  targetTitle = '';
  loading = signal(false);
  error = signal('');
  before = signal<AtsReport | null>(null);
  result = signal<TailorResponse | null>(null);
  confirmed = signal(new Set<string>());
  private parsed: Resume | null = null;

  reset() {
    this.before.set(null);
    this.result.set(null);
    this.parsed = null;
    this.confirmed.set(new Set());
  }

  private resolveResume(): Observable<Resume> | null {
    const src = this.input().source();
    if (!src) return null;
    if (this.parsed) return of(this.parsed);
    const obs = src.kind === 'file' ? this.api.parseFile(src.file).pipe(map(p => p.resume))
      : src.kind === 'text' ? this.api.parseText(src.text).pipe(map(p => p.resume))
      : of(structuredClone(this.store.resume()));
    return obs.pipe(map(r => (this.parsed = r)));
  }

  analyze() {
    if (!this.jd.trim()) { this.error.set('Please paste a job description.'); return; }
    this.parsed = null;
    const res = this.resolveResume();
    if (!res) { this.error.set('Please upload or paste your resume.'); return; }
    this.run(res.pipe(switchMap(resume => this.api.score({ resume, jobDescription: this.jd }))), r => {
      this.before.set(r);
      this.result.set(null);
      this.confirmed.set(new Set());
    });
  }

  tailor() {
    const res = this.resolveResume();
    if (!res) return;
    this.run(res.pipe(switchMap(resume => this.api.tailor({
      resume, jobDescription: this.jd, confirmedSkills: [...this.confirmed()], targetTitle: this.targetTitle
    }))), r => this.result.set(r));
  }

  toggle(s: string) {
    const next = new Set(this.confirmed());
    next.has(s) ? next.delete(s) : next.add(s);
    this.confirmed.set(next);
  }

  download(resume: Resume, format: 'pdf' | 'docx') {
    this.api.download(resume, format).subscribe({ error: e => this.error.set(errorMessage(e)) });
  }

  edit(resume: Resume) {
    this.store.set(normalizeResume(resume));
    this.router.navigate(['/builder']);
  }

  private run<T>(obs: Observable<T>, next: (v: T) => void) {
    this.error.set('');
    this.loading.set(true);
    obs.subscribe({
      next: v => { next(v); this.loading.set(false); },
      error: e => { this.error.set(errorMessage(e)); this.loading.set(false); }
    });
  }
}
