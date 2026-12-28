import { Component, input } from '@angular/core';
import { Resume } from '../core/models';

@Component({
  selector: 'app-resume-preview',
  template: `
    @let r = resume();
    <div class="paper">
      <h1>{{ r.fullName || 'Your Name' }}</h1>
      @if (r.title) { <div class="p-title">{{ r.title }}</div> }
      <div class="p-contact">{{ join([r.email, r.phone, r.location, r.linkedin, r.website], ' | ') }}</div>

      @if (r.summary) {
        <h2>PROFESSIONAL SUMMARY</h2>
        <p>{{ r.summary }}</p>
      }
      @if (r.skills.length) {
        <h2>SKILLS</h2>
        <p>{{ r.skills.join(', ') }}</p>
      }
      @if (hasAny(r.experience, 'role')) {
        <h2>PROFESSIONAL EXPERIENCE</h2>
        @for (e of r.experience; track $index) {
          @if (e.role || e.company) {
            <div class="p-row"><b>{{ join([e.role, e.company], ', ') }}</b><b>{{ dates(e.startDate, e.endDate) }}</b></div>
            @if (e.location) { <div class="p-sub">{{ e.location }}</div> }
            <ul>@for (b of e.bullets; track $index) { @if (b.trim()) { <li>{{ b }}</li> } }</ul>
          }
        }
      }
      @if (hasAny(r.projects, 'name')) {
        <h2>PROJECTS</h2>
        @for (p of r.projects; track $index) {
          @if (p.name) {
            <div class="p-row"><b>{{ join([p.name, p.technologies], ' | ') }}</b><span>{{ p.link }}</span></div>
            <ul>@for (b of p.bullets; track $index) { @if (b.trim()) { <li>{{ b }}</li> } }</ul>
          }
        }
      }
      @if (hasAny(r.education, 'degree') || hasAny(r.education, 'institution')) {
        <h2>EDUCATION</h2>
        @for (e of r.education; track $index) {
          @if (e.degree || e.institution) {
            <div class="p-row"><b>{{ join([e.degree, e.institution], ', ') }}</b><b>{{ dates(e.startDate, e.endDate) }}</b></div>
            @if (e.location || e.grade) { <div class="p-sub">{{ join([e.location, e.grade], ' | ') }}</div> }
          }
        }
      }
      @if (r.certifications.length) {
        <h2>CERTIFICATIONS</h2>
        <ul>@for (c of r.certifications; track $index) { @if (c.trim()) { <li>{{ c }}</li> } }</ul>
      }
    </div>
  `
})
export class ResumePreviewComponent {
  resume = input.required<Resume>();

  join(parts: (string | undefined)[], sep: string) {
    return parts.filter(p => p && p.trim()).join(sep);
  }

  dates(s: string, e: string) {
    if (!s && !e) return '';
    if (!s) return e;
    return `${s} - ${e || 'Present'}`;
  }

  hasAny(items: any[], key: string) {
    return items.some(i => i[key]?.trim());
  }
}
