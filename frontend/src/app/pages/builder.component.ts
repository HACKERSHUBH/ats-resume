import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, errorMessage } from '../core/api.service';
import { AtsReport, Resume, emptyEducation, emptyExperience, emptyProject, emptyResume, sampleResume } from '../core/models';
import { ResumeStore } from '../core/resume-store.service';
import { AtsReportComponent } from '../shared/ats-report.component';
import { ResumePreviewComponent } from '../shared/resume-preview.component';

const ACTION_VERBS = ['Architected', 'Automated', 'Delivered', 'Designed', 'Developed', 'Drove', 'Engineered', 'Implemented',
  'Improved', 'Increased', 'Launched', 'Led', 'Migrated', 'Optimized', 'Reduced', 'Scaled', 'Spearheaded', 'Streamlined'];

@Component({
  selector: 'app-builder',
  imports: [FormsModule, AtsReportComponent, ResumePreviewComponent],
  template: `
    <div class="builder-head">
      <h1>ATS-Friendly Resume Builder</h1>
      <div class="actions">
        <label class="btn">Import resume<input type="file" accept=".pdf,.docx,.txt" hidden (change)="importFile($event)" /></label>
        <button (click)="loadSample()">Load sample</button>
        <button (click)="clear()">Clear</button>
        <button class="primary" (click)="download('pdf')">Download PDF</button>
        <button class="primary" (click)="download('docx')">Download DOCX</button>
      </div>
    </div>
    @if (error()) { <p class="error">{{ error() }}</p> }

    <div class="builder">
      <form class="editor" (input)="save()" (change)="save()" (submit)="$event.preventDefault()">
        <details open>
          <summary>Personal details</summary>
          <div class="fields">
            <label>Full name<input name="fullName" [(ngModel)]="r.fullName" /></label>
            <label>Headline / target title<input name="title" [(ngModel)]="r.title" placeholder="e.g. Senior Java Developer" /></label>
            <label>Email<input name="email" type="email" [(ngModel)]="r.email" /></label>
            <label>Phone<input name="phone" [(ngModel)]="r.phone" /></label>
            <label>Location<input name="location" [(ngModel)]="r.location" placeholder="City, State" /></label>
            <label>LinkedIn<input name="linkedin" [(ngModel)]="r.linkedin" placeholder="linkedin.com/in/you" /></label>
            <label class="wide">Website / GitHub<input name="website" [(ngModel)]="r.website" /></label>
          </div>
        </details>

        <details open>
          <summary>Professional summary</summary>
          <p class="tip">3-4 lines. Include your target title, years of experience, top 3-5 skills from the job and one headline achievement. No "I/me/my".</p>
          <textarea name="summary" rows="4" [(ngModel)]="r.summary"></textarea>
          <small class="muted">{{ words(r.summary) }} words</small>
        </details>

        <details open>
          <summary>Skills</summary>
          <p class="tip">Comma-separated. Use exact names from job descriptions (e.g. "Spring Boot", "Kubernetes", "CI/CD").</p>
          <textarea name="skills" rows="3" [ngModel]="skillsText" (ngModelChange)="setSkills($event)"></textarea>
        </details>

        <details open>
          <summary>Professional experience</summary>
          <p class="tip">Reverse-chronological. 3-6 bullets per role, each starting with an action verb and containing a number. Try: {{ verbs }}.</p>
          @for (e of r.experience; track $index; let i = $index) {
            <div class="entry">
              <div class="fields">
                <label>Job title<input [name]="'role' + i" [(ngModel)]="e.role" /></label>
                <label>Company<input [name]="'company' + i" [(ngModel)]="e.company" /></label>
                <label>Location<input [name]="'eloc' + i" [(ngModel)]="e.location" /></label>
                <div class="pair">
                  <label>Start<input [name]="'es' + i" [(ngModel)]="e.startDate" placeholder="Mar 2021" /></label>
                  <label>End<input [name]="'ee' + i" [(ngModel)]="e.endDate" placeholder="Present" /></label>
                </div>
              </div>
              @for (b of e.bullets; track $index; let j = $index) {
                <div class="bullet">
                  <span>•</span>
                  <textarea rows="2" [name]="'eb' + i + '_' + j" [(ngModel)]="e.bullets[j]" [class.warn]="weak(e.bullets[j])"></textarea>
                  <button type="button" class="icon-btn" (click)="e.bullets.splice(j, 1); save()">✕</button>
                </div>
                @if (weak(e.bullets[j]); as w) { <small class="warn-text">{{ w }}</small> }
              }
              <div class="row-actions">
                <button type="button" (click)="e.bullets.push(''); save()">+ Bullet</button>
                <button type="button" class="danger" (click)="r.experience.splice(i, 1); save()">Remove role</button>
              </div>
            </div>
          }
          <button type="button" (click)="r.experience.push(newExp()); save()">+ Add experience</button>
        </details>

        <details>
          <summary>Projects</summary>
          @for (p of r.projects; track $index; let i = $index) {
            <div class="entry">
              <div class="fields">
                <label>Project name<input [name]="'pn' + i" [(ngModel)]="p.name" /></label>
                <label>Technologies<input [name]="'pt' + i" [(ngModel)]="p.technologies" /></label>
                <label class="wide">Link<input [name]="'pl' + i" [(ngModel)]="p.link" /></label>
              </div>
              @for (b of p.bullets; track $index; let j = $index) {
                <div class="bullet">
                  <span>•</span>
                  <textarea rows="2" [name]="'pb' + i + '_' + j" [(ngModel)]="p.bullets[j]"></textarea>
                  <button type="button" class="icon-btn" (click)="p.bullets.splice(j, 1); save()">✕</button>
                </div>
              }
              <div class="row-actions">
                <button type="button" (click)="p.bullets.push(''); save()">+ Bullet</button>
                <button type="button" class="danger" (click)="r.projects.splice(i, 1); save()">Remove project</button>
              </div>
            </div>
          }
          <button type="button" (click)="r.projects.push(newProject()); save()">+ Add project</button>
        </details>

        <details open>
          <summary>Education</summary>
          @for (e of r.education; track $index; let i = $index) {
            <div class="entry">
              <div class="fields">
                <label>Degree<input [name]="'deg' + i" [(ngModel)]="e.degree" placeholder="B.S. Computer Science" /></label>
                <label>Institution<input [name]="'inst' + i" [(ngModel)]="e.institution" /></label>
                <label>Location<input [name]="'edl' + i" [(ngModel)]="e.location" /></label>
                <label>Grade<input [name]="'gr' + i" [(ngModel)]="e.grade" placeholder="GPA: 3.7/4.0" /></label>
                <div class="pair">
                  <label>Start<input [name]="'eds' + i" [(ngModel)]="e.startDate" /></label>
                  <label>End<input [name]="'ede' + i" [(ngModel)]="e.endDate" /></label>
                </div>
              </div>
              <button type="button" class="danger" (click)="r.education.splice(i, 1); save()">Remove</button>
            </div>
          }
          <button type="button" (click)="r.education.push(newEdu()); save()">+ Add education</button>
        </details>

        <details>
          <summary>Certifications</summary>
          @for (c of r.certifications; track $index; let i = $index) {
            <div class="bullet">
              <span>•</span>
              <input [name]="'cert' + i" [(ngModel)]="r.certifications[i]" />
              <button type="button" class="icon-btn" (click)="r.certifications.splice(i, 1); save()">✕</button>
            </div>
          }
          <button type="button" (click)="r.certifications.push(''); save()">+ Add certification</button>
        </details>

        <details open>
          <summary>Check ATS score</summary>
          <textarea name="jd" rows="6" placeholder="Optional: paste a job description to measure keyword match" [(ngModel)]="jd"></textarea>
          <div class="actions">
            <button type="button" class="primary" (click)="checkScore()" [disabled]="loading()">{{ loading() ? 'Scoring...' : 'Check score' }}</button>
          </div>
          @if (report(); as rep) { <app-ats-report [report]="rep" /> }
        </details>
      </form>

      <div class="preview-wrap sticky"><app-resume-preview [resume]="view()" /></div>
    </div>
  `
})
export class BuilderComponent {
  private api = inject(ApiService);
  private store = inject(ResumeStore);
  r: Resume = structuredClone(this.store.resume());
  view = signal<Resume>(this.r);
  skillsText = this.r.skills.join(', ');
  jd = '';
  verbs = ACTION_VERBS.join(', ');
  loading = signal(false);
  error = signal('');
  report = signal<AtsReport | null>(null);
  newExp = emptyExperience;
  newEdu = emptyEducation;
  newProject = emptyProject;

  save() {
    this.store.set(this.r);
    this.view.set(structuredClone(this.r));
  }

  setSkills(text: string) {
    this.skillsText = text;
    this.r.skills = text.split(/[,\n]/).map(s => s.trim()).filter(Boolean);
    this.save();
  }

  load(resume: Resume) {
    this.r = structuredClone(resume);
    this.skillsText = this.r.skills.join(', ');
    this.report.set(null);
    this.save();
  }

  loadSample() { this.load(sampleResume()); }

  clear() {
    if (confirm('Clear all resume content?')) this.load(emptyResume());
  }

  importFile(e: Event) {
    const input = e.target as HTMLInputElement;
    const f = input.files?.[0];
    if (!f) return;
    this.api.parseFile(f).subscribe({
      next: p => { this.load({ ...emptyResume(), ...p.resume }); input.value = ''; },
      error: err => this.error.set(errorMessage(err))
    });
  }

  download(format: 'pdf' | 'docx') {
    this.error.set('');
    this.api.download(this.r, format).subscribe({ error: e => this.error.set(errorMessage(e)) });
  }

  checkScore() {
    this.loading.set(true);
    this.api.score({ resume: this.r, jobDescription: this.jd }).subscribe({
      next: rep => { this.report.set(rep); this.loading.set(false); },
      error: e => { this.error.set(errorMessage(e)); this.loading.set(false); }
    });
  }

  words(s: string) {
    return s.trim() ? s.trim().split(/\s+/).length : 0;
  }

  weak(b: string): string {
    const t = (b || '').trim();
    if (t.length < 15) return '';
    if (/^(responsible for|worked on|helped|assisted|involved in|participated in|tasked with)/i.test(t))
      return 'Start with a strong action verb instead.';
    if (!/\d/.test(t)) return 'Add a measurable result (%, $, time, users, scale).';
    if (t.split(/\s+/).length > 35) return 'Too long - keep bullets under 35 words.';
    return '';
  }
}
