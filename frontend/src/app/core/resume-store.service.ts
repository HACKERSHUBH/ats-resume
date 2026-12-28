import { Injectable, signal } from '@angular/core';
import { Resume, emptyResume, normalizeResume } from './models';

const KEY = 'ats-resume-builder';

@Injectable({ providedIn: 'root' })
export class ResumeStore {
  readonly resume = signal<Resume>(this.load());

  set(resume: Resume) {
    const copy = structuredClone(resume);
    this.resume.set(copy);
    localStorage.setItem(KEY, JSON.stringify(copy));
  }

  private load(): Resume {
    try {
      const raw = localStorage.getItem(KEY);
      return raw ? normalizeResume(JSON.parse(raw)) : emptyResume();
    } catch {
      return emptyResume();
    }
  }
}
