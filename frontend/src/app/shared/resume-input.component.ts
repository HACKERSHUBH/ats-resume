import { Component, inject, model, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ResumeStore } from '../core/resume-store.service';

export type ResumeSource = { kind: 'file'; file: File } | { kind: 'text'; text: string } | { kind: 'builder' };

@Component({
  selector: 'app-resume-input',
  imports: [FormsModule],
  template: `
    <div class="tabs">
      <button type="button" [class.active]="mode() === 'file'" (click)="mode.set('file')">Upload file</button>
      <button type="button" [class.active]="mode() === 'text'" (click)="mode.set('text')">Paste text</button>
      @if (store.resume().fullName) {
        <button type="button" [class.active]="mode() === 'builder'" (click)="mode.set('builder')">From builder</button>
      }
    </div>
    @switch (mode()) {
      @case ('file') {
        <label class="drop" [class.has]="file()">
          <input type="file" accept=".pdf,.docx,.txt" (change)="pick($event)" hidden />
          @if (file(); as f) { <b>{{ f.name }}</b> <span class="muted">click to change</span> }
          @else { <b>Choose resume</b> <span class="muted">PDF, DOCX or TXT (max 5MB)</span> }
        </label>
      }
      @case ('text') {
        <textarea rows="12" placeholder="Paste your resume text here..." [(ngModel)]="text"></textarea>
      }
      @case ('builder') {
        <div class="drop has"><b>{{ store.resume().fullName }}</b><span class="muted">resume saved in the builder</span></div>
      }
    }
  `
})
export class ResumeInputComponent {
  store = inject(ResumeStore);
  mode = signal<'file' | 'text' | 'builder'>('file');
  file = signal<File | null>(null);
  text = model('');
  changed = output<void>();

  pick(e: Event) {
    const f = (e.target as HTMLInputElement).files?.[0];
    if (f) { this.file.set(f); this.changed.emit(); }
  }

  source(): ResumeSource | null {
    if (this.mode() === 'file') return this.file() ? { kind: 'file', file: this.file()! } : null;
    if (this.mode() === 'text') return this.text().trim() ? { kind: 'text', text: this.text() } : null;
    return { kind: 'builder' };
  }
}
