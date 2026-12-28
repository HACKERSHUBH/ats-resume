import { CdkDrag, CdkDragDrop, CdkDragHandle, CdkDropList, moveItemInArray, transferArrayItem } from '@angular/cdk/drag-drop';
import { NgTemplateOutlet } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, errorMessage } from '../core/api.service';
import {
  ATS_FONTS, AtsReport, Correction, CustomSection, LAYOUT_PRESETS, Layout, Resume, SECTION_TEMPLATES, SectionKey,
  emptyAward, emptyEducation, emptyExperience, emptyProject, emptyResume, flattenSkills, normalizeResume, sampleResume
} from '../core/models';
import { ResumeStore } from '../core/resume-store.service';
import { AtsReportComponent } from '../shared/ats-report.component';
import { ResumePreviewComponent } from '../shared/resume-preview.component';

const ACTION_VERBS = ['Architected', 'Automated', 'Delivered', 'Designed', 'Developed', 'Drove', 'Engineered', 'Implemented',
  'Improved', 'Increased', 'Launched', 'Led', 'Migrated', 'Optimized', 'Reduced', 'Scaled', 'Spearheaded', 'Streamlined'];

const SECTION_TITLES: Record<SectionKey, string> = {
  summary: 'Professional summary', skills: 'Skills', experience: 'Professional experience',
  projects: 'Projects', education: 'Education', certifications: 'Certifications', awards: 'Awards'
};

interface Pick extends Correction { selected: boolean; }

@Component({
  selector: 'app-builder',
  imports: [FormsModule, NgTemplateOutlet, CdkDropList, CdkDrag, CdkDragHandle, AtsReportComponent, ResumePreviewComponent],
  template: `
    <div class="builder-head">
      <h1>ATS-Friendly Resume Builder</h1>
      <div class="actions">
        <label class="btn">Import resume<input type="file" accept=".pdf,.docx,.txt" hidden (change)="importFile($event)" /></label>
        <button (click)="loadSample()">Load sample</button>
        <button (click)="clear()">Clear</button>
        <button (click)="proofread()" [disabled]="checking()">{{ checking() ? 'Checking...' : 'Autocorrect' }}</button>
        <button class="primary" (click)="download('pdf')">Download PDF</button>
        <button class="primary" (click)="download('docx')">Download DOCX</button>
      </div>
    </div>
    @if (error()) { <p class="error">{{ error() }}</p> }
    @if (info()) { <p class="muted">{{ info() }}</p> }

    @if (corrections(); as cs) {
      <div class="panel corrections">
        <div class="row-actions">
          <h3>{{ cs.length ? cs.length + ' suggested correction(s)' : 'No spelling or grammar issues found' }}</h3>
          <button type="button" class="icon-btn" (click)="corrections.set(null)">✕</button>
        </div>
        @for (c of cs; track $index) {
          <label class="corr">
            <input type="checkbox" [(ngModel)]="c.selected" />
            <span class="tag" [class.spell]="c.type === 'spelling'">{{ c.type }}</span>
            <span class="where">{{ where(c.path) }}</span>
            <s>{{ c.original }}</s> → <b>{{ c.replacement }}</b>
            <small class="muted">{{ c.message }}</small>
          </label>
        }
        @if (cs.length) {
          <div class="actions"><button class="primary" (click)="applyCorrections()">Apply selected</button></div>
        }
      </div>
    }

    <div class="builder">
      <div class="editor" (input)="save()" (change)="save()">
        <div class="sec">
          <div class="sec-head" (click)="toggle('personal')"><span class="caret">{{ open('personal') ? '▾' : '▸' }}</span>Personal details</div>
          @if (open('personal')) {
            <div class="fields">
              <label>Full name<input [(ngModel)]="r.fullName" /></label>
              <label>Headline / target title<input [(ngModel)]="r.title" placeholder="e.g. Senior Java Developer" /></label>
              <label>Email<input type="email" [(ngModel)]="r.email" /></label>
              <label>Phone<input [(ngModel)]="r.phone" /></label>
              <label>Location<input [(ngModel)]="r.location" placeholder="City, State" /></label>
              <label>LinkedIn<input [(ngModel)]="r.linkedin" placeholder="linkedin.com/in/you" /></label>
              <label class="wide">Website / GitHub<input [(ngModel)]="r.website" /></label>
            </div>
          }
        </div>

        <div class="sec">
          <div class="sec-head" (click)="toggle('layout')"><span class="caret">{{ open('layout') ? '▾' : '▸' }}</span>Layout &amp; formatting</div>
          @if (open('layout')) {
            <div class="presets">
              @for (p of presets; track p) { <button type="button" (click)="applyPreset(p)">{{ p }}</button> }
            </div>
            <div class="fields">
              <label>Font family
                <select [(ngModel)]="r.layout.fontFamily">@for (f of fonts; track f) { <option [value]="f">{{ f }}</option> }</select>
              </label>
              <label>Font size: {{ r.layout.fontSize }}pt<input type="range" min="9" max="12" step="0.5" [(ngModel)]="r.layout.fontSize" /></label>
              <label>Margins: {{ r.layout.margin }}in<input type="range" min="0.4" max="1" step="0.05" [(ngModel)]="r.layout.margin" /></label>
              <label>Line spacing: {{ r.layout.lineHeight }}<input type="range" min="1" max="1.6" step="0.05" [(ngModel)]="r.layout.lineHeight" /></label>
              <label>Paragraph spacing: {{ r.layout.paragraphSpacing }}pt<input type="range" min="0" max="10" step="0.5" [(ngModel)]="r.layout.paragraphSpacing" /></label>
              <label>Section spacing: {{ r.layout.sectionSpacing }}pt<input type="range" min="2" max="20" step="1" [(ngModel)]="r.layout.sectionSpacing" /></label>
              <label>Header alignment
                <select [(ngModel)]="r.layout.headerAlign"><option value="center">Center</option><option value="left">Left</option></select>
              </label>
              <label>Body alignment
                <select [(ngModel)]="r.layout.bodyAlign"><option value="left">Left</option><option value="justify">Justified</option></select>
              </label>
            </div>
            <p class="tip">PDF uses the closest standard font (Helvetica or Times) so every ATS can read it; DOCX keeps the exact font.</p>
          }
        </div>

        <div cdkDropList class="sections" (cdkDropListDropped)="move(r.sectionOrder, $event)">
          @for (s of r.sectionOrder; track s) {
            <div class="sec" cdkDrag cdkDragLockAxis="y">
              <div class="sec-head">
                <span class="handle" cdkDragHandle title="Drag to reorder section">⠿</span>
                <span class="grow" (click)="toggle(s)"><span class="caret">{{ open(s) ? '▾' : '▸' }}</span>{{ sectionTitle(s) }}</span>
                @if (custom(s)) { <button type="button" class="icon-btn danger" title="Delete section" (click)="removeSection(s)">✕</button> }
              </div>
              @if (open(s)) {
                @switch (s) {
                  @case ('summary') {
                    <p class="tip">3-4 lines: target title, years of experience, top 3-5 job skills and one headline achievement. No "I/me/my".</p>
                    <textarea rows="4" [(ngModel)]="r.summary"></textarea>
                    <small class="muted">{{ words(r.summary) }} words</small>
                  }
                  @case ('skills') {
                    <div class="fields three">
                      <label>Style
                        <select [(ngModel)]="r.layout.skillsStyle">
                          <option value="inline">Inline - Bold heading: skills</option>
                          <option value="stacked">Stacked - heading above skills</option>
                        </select>
                      </label>
                      <label>Space above heading: {{ r.layout.skillSpaceAbove }}pt<input type="range" min="0" max="12" step="0.5" [(ngModel)]="r.layout.skillSpaceAbove" /></label>
                      <label>Space below heading: {{ r.layout.skillSpaceBelow }}pt<input type="range" min="0" max="12" step="0.5" [(ngModel)]="r.layout.skillSpaceBelow" /></label>
                    </div>
                    <p class="tip">Drag skills between categories. Leave the category empty for a plain list. Use exact names from job descriptions.</p>
                    <div cdkDropList (cdkDropListDropped)="move(r.skillGroups, $event)">
                      @for (g of r.skillGroups; track $index; let gi = $index) {
                        <div class="entry" cdkDrag cdkDragLockAxis="y">
                          <div class="entry-head">
                            <span class="handle" cdkDragHandle>⠿</span>
                            <input class="cat" [(ngModel)]="g.category" placeholder="Category (e.g. Languages) - optional" />
                            <button type="button" class="icon-btn" (click)="r.skillGroups.splice(gi, 1); save()">✕</button>
                          </div>
                          <div class="chips" cdkDropList cdkDropListOrientation="mixed" [id]="'sk-' + gi" [cdkDropListData]="g.items"
                               [cdkDropListConnectedTo]="skillListIds()" (cdkDropListDropped)="transfer($event)">
                            @for (it of g.items; track $index; let ii = $index) {
                              <span class="chip-edit" cdkDrag>{{ it }}<button type="button" (click)="g.items.splice(ii, 1); save()">×</button></span>
                            }
                            <input class="chip-input" placeholder="Add skill, press Enter" (keydown.enter)="addSkills(g.items, $event)" (blur)="addSkills(g.items, $event)" />
                          </div>
                        </div>
                      }
                    </div>
                    <button type="button" (click)="r.skillGroups.push({ category: '', items: [] }); save()">+ Add category</button>
                  }
                  @case ('experience') {
                    <p class="tip">Reverse-chronological. 3-6 bullets per role starting with an action verb and a number. Drag bullets between roles. Try: {{ verbs }}.</p>
                    <div cdkDropList (cdkDropListDropped)="move(r.experience, $event)">
                      @for (e of r.experience; track $index; let i = $index) {
                        <div class="entry" cdkDrag cdkDragLockAxis="y">
                          <div class="entry-head"><span class="handle" cdkDragHandle>⠿</span><b>{{ e.role || 'New role' }}{{ e.company ? ' - ' + e.company : '' }}</b></div>
                          <div class="fields">
                            <label>Job title<input [(ngModel)]="e.role" /></label>
                            <label>Company<input [(ngModel)]="e.company" /></label>
                            <label>Location<input [(ngModel)]="e.location" /></label>
                            <div class="pair">
                              <label>Start<input [(ngModel)]="e.startDate" placeholder="Mar 2021" /></label>
                              <label>End<input [(ngModel)]="e.endDate" placeholder="Present" /></label>
                            </div>
                          </div>
                          <div class="bullets" cdkDropList [id]="'exp-' + i" [cdkDropListData]="e.bullets"
                               [cdkDropListConnectedTo]="bulletListIds()" (cdkDropListDropped)="transfer($event)">
                            @for (b of e.bullets; track $index; let j = $index) {
                              <div class="bullet" cdkDrag>
                                <span class="handle" cdkDragHandle>⠿</span>
                                <textarea rows="2" [(ngModel)]="e.bullets[j]" [class.warn]="weak(e.bullets[j])"></textarea>
                                <button type="button" class="icon-btn" (click)="e.bullets.splice(j, 1); save()">✕</button>
                              </div>
                              @if (weak(e.bullets[j]); as w) { <small class="warn-text">{{ w }}</small> }
                            }
                          </div>
                          <div class="row-actions">
                            <button type="button" (click)="e.bullets.push(''); save()">+ Bullet</button>
                            <button type="button" class="danger" (click)="r.experience.splice(i, 1); save()">Remove role</button>
                          </div>
                        </div>
                      }
                    </div>
                    <button type="button" (click)="r.experience.push(newExp()); save()">+ Add experience</button>
                  }
                  @case ('projects') {
                    <div cdkDropList (cdkDropListDropped)="move(r.projects, $event)">
                      @for (p of r.projects; track $index; let i = $index) {
                        <div class="entry" cdkDrag cdkDragLockAxis="y">
                          <div class="entry-head"><span class="handle" cdkDragHandle>⠿</span><b>{{ p.name || 'New project' }}</b></div>
                          <div class="fields">
                            <label>Project name<input [(ngModel)]="p.name" /></label>
                            <label>Date (optional)<input [(ngModel)]="p.date" placeholder="Jan 2024 - Mar 2024" /></label>
                          </div>
                          <label class="lbl">Description<textarea rows="3" [(ngModel)]="p.description" placeholder="What you built, the tools used and the measurable result."></textarea></label>
                          <button type="button" class="danger" (click)="r.projects.splice(i, 1); save()">Remove project</button>
                        </div>
                      }
                    </div>
                    <button type="button" (click)="r.projects.push(newProject()); save()">+ Add project</button>
                  }
                  @case ('education') {
                    <div cdkDropList (cdkDropListDropped)="move(r.education, $event)">
                      @for (e of r.education; track $index; let i = $index) {
                        <div class="entry" cdkDrag cdkDragLockAxis="y">
                          <div class="entry-head"><span class="handle" cdkDragHandle>⠿</span><b>{{ e.degree || 'New education' }}</b></div>
                          <div class="fields">
                            <label>Degree<input [(ngModel)]="e.degree" placeholder="B.S. Computer Science" /></label>
                            <label>Institution<input [(ngModel)]="e.institution" /></label>
                            <label>Location<input [(ngModel)]="e.location" /></label>
                            <label>Grade<input [(ngModel)]="e.grade" placeholder="GPA: 3.7/4.0" /></label>
                            <div class="pair">
                              <label>Start<input [(ngModel)]="e.startDate" /></label>
                              <label>End<input [(ngModel)]="e.endDate" /></label>
                            </div>
                          </div>
                          <button type="button" class="danger" (click)="r.education.splice(i, 1); save()">Remove</button>
                        </div>
                      }
                    </div>
                    <button type="button" (click)="r.education.push(newEdu()); save()">+ Add education</button>
                  }
                  @case ('certifications') {
                    <div cdkDropList (cdkDropListDropped)="move(r.certifications, $event)">
                      @for (c of r.certifications; track $index; let i = $index) {
                        <div class="bullet" cdkDrag cdkDragLockAxis="y">
                          <span class="handle" cdkDragHandle>⠿</span>
                          <input [(ngModel)]="r.certifications[i]" />
                          <button type="button" class="icon-btn" (click)="r.certifications.splice(i, 1); save()">✕</button>
                        </div>
                      }
                    </div>
                    <button type="button" (click)="r.certifications.push(''); save()">+ Add certification</button>
                  }
                  @case ('awards') {
                    <ng-container *ngTemplateOutlet="itemsTpl; context: { items: r.awards, labels: awardLabels, noun: 'award' }" />
                  }
                  @default {
                    @if (custom(s); as c) {
                      <label class="lbl">Section heading<input [(ngModel)]="c.title" placeholder="e.g. Volunteer Experience" /></label>
                      <ng-container *ngTemplateOutlet="itemsTpl; context: { items: c.items, labels: c.labels ?? defaultLabels, noun: 'entry' }" />
                    }
                  }
                }
              }
            </div>
          }
        </div>

        <div class="sec add-section">
          <b>Add a section</b>
          <select [(ngModel)]="templateIndex">
            @for (t of templates; track t.title; let i = $index) { <option [ngValue]="i">{{ t.title }}</option> }
          </select>
          <button type="button" class="primary" (click)="addSection()">+ Add section</button>
        </div>

        <ng-template #itemsTpl let-items="items" let-labels="labels" let-noun="noun">
          <div cdkDropList (cdkDropListDropped)="move(items, $event)">
            @for (a of items; track $index; let i = $index) {
              <div class="entry" cdkDrag cdkDragLockAxis="y">
                <div class="entry-head"><span class="handle" cdkDragHandle>⠿</span><b>{{ a.title || 'New ' + noun }}</b></div>
                <div class="fields">
                  <label>{{ labels.title }}<input [(ngModel)]="a.title" /></label>
                  <label>{{ labels.organization }}<input [(ngModel)]="a.organization" /></label>
                  <label>{{ labels.date }} (optional)<input [(ngModel)]="a.date" placeholder="2024" /></label>
                </div>
                <label class="lbl">{{ labels.description }}<textarea rows="2" [(ngModel)]="a.description"></textarea></label>
                <button type="button" class="danger" (click)="items.splice(i, 1); save()">Remove {{ noun }}</button>
              </div>
            }
          </div>
          <button type="button" (click)="items.push(newItem()); save()">+ Add {{ noun }}</button>
        </ng-template>

        <div class="sec">
          <div class="sec-head" (click)="toggle('score')"><span class="caret">{{ open('score') ? '▾' : '▸' }}</span>Check ATS score</div>
          @if (open('score')) {
            <textarea rows="6" placeholder="Optional: paste a job description to measure keyword match" [(ngModel)]="jd"></textarea>
            <div class="actions">
              <button type="button" class="primary" (click)="checkScore()" [disabled]="loading()">{{ loading() ? 'Scoring...' : 'Check score' }}</button>
            </div>
            @if (report(); as rep) { <app-ats-report [report]="rep" /> }
          }
        </div>
      </div>

      <div class="preview-wrap sticky"><app-resume-preview [resume]="view()" /></div>
    </div>
  `
})
export class BuilderComponent {
  private api = inject(ApiService);
  private store = inject(ResumeStore);
  r: Resume = normalizeResume(structuredClone(this.store.resume()));
  view = signal<Resume>(structuredClone(this.r));
  jd = '';
  verbs = ACTION_VERBS.join(', ');
  titles = SECTION_TITLES;
  fonts = ATS_FONTS;
  presets = Object.keys(LAYOUT_PRESETS);
  loading = signal(false);
  checking = signal(false);
  error = signal('');
  info = signal('');
  report = signal<AtsReport | null>(null);
  corrections = signal<Pick[] | null>(null);
  private opened = signal(new Set<string>(['personal', 'summary', 'skills', 'experience', 'projects', 'education', 'awards']));
  private counts = signal({ exp: 0, skills: 0 });
  bulletListIds = computed(() => Array.from({ length: this.counts().exp }, (_, i) => 'exp-' + i));
  skillListIds = computed(() => Array.from({ length: this.counts().skills }, (_, i) => 'sk-' + i));
  newExp = emptyExperience;
  newEdu = emptyEducation;
  newProject = emptyProject;
  newItem = () => emptyAward();
  templates = SECTION_TEMPLATES;
  templateIndex = 0;
  awardLabels = { title: 'Award title', organization: 'Organization', date: 'Date', description: 'Description' };
  defaultLabels = SECTION_TEMPLATES[SECTION_TEMPLATES.length - 1].labels;

  custom(key: string): CustomSection | undefined {
    return this.r.customSections.find(c => 'custom-' + c.id === key);
  }

  sectionTitle(key: string) {
    return (SECTION_TITLES as Record<string, string>)[key] ?? (this.custom(key)?.title || 'Untitled section');
  }

  addSection() {
    const t = SECTION_TEMPLATES[this.templateIndex];
    const id = Date.now().toString(36);
    this.r.customSections.push({ id, title: t.title, labels: { ...t.labels }, items: structuredClone(t.items) });
    this.r.sectionOrder.push('custom-' + id);
    this.toggle('custom-' + id);
    this.save();
  }

  removeSection(key: string) {
    if (!confirm(`Delete the "${this.sectionTitle(key)}" section?`)) return;
    this.r.customSections = this.r.customSections.filter(c => 'custom-' + c.id !== key);
    this.r.sectionOrder = this.r.sectionOrder.filter(s => s !== key);
    this.save();
  }

  constructor() {
    this.syncCounts();
  }

  open(k: string) { return this.opened().has(k); }

  toggle(k: string) {
    const s = new Set(this.opened());
    s.has(k) ? s.delete(k) : s.add(k);
    this.opened.set(s);
  }

  save() {
    this.r.skills = flattenSkills(this.r.skillGroups);
    for (const k of ['fontSize', 'margin', 'lineHeight', 'paragraphSpacing', 'sectionSpacing', 'skillSpaceAbove', 'skillSpaceBelow'] as const) {
      this.r.layout[k] = Number(this.r.layout[k]);
    }
    this.store.set(this.r);
    this.view.set(structuredClone(this.r));
    this.syncCounts();
  }

  private syncCounts() {
    const c = { exp: this.r.experience.length, skills: this.r.skillGroups.length };
    const p = this.counts();
    if (c.exp !== p.exp || c.skills !== p.skills) this.counts.set(c);
  }

  move<T>(list: T[], e: CdkDragDrop<unknown>) {
    moveItemInArray(list, e.previousIndex, e.currentIndex);
    this.save();
  }

  transfer(e: CdkDragDrop<string[]>) {
    if (e.previousContainer === e.container) moveItemInArray(e.container.data, e.previousIndex, e.currentIndex);
    else transferArrayItem(e.previousContainer.data, e.container.data, e.previousIndex, e.currentIndex);
    this.save();
  }

  addSkills(items: string[], e: Event) {
    const input = e.target as HTMLInputElement;
    const vals = input.value.split(/[,;\n]/).map(s => s.trim()).filter(Boolean);
    if (!vals.length) return;
    e.preventDefault();
    for (const v of vals) if (!items.some(i => i.toLowerCase() === v.toLowerCase())) items.push(v);
    input.value = '';
    this.save();
  }

  applyPreset(name: string) {
    this.r.layout = { ...this.r.layout, ...LAYOUT_PRESETS[name] } as Layout;
    this.save();
  }

  load(resume: Resume) {
    this.r = normalizeResume(structuredClone(resume));
    this.report.set(null);
    this.corrections.set(null);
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
    this.error.set('');
    this.api.parseFile(f).subscribe({
      next: p => {
        this.load(p.resume);
        this.info.set(`Imported with the original section order, skill categories and font (${this.r.layout.fontFamily} ${this.r.layout.fontSize}pt). Review each section.`);
        input.value = '';
      },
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

  proofread() {
    this.checking.set(true);
    this.error.set('');
    this.api.proofread(this.r).subscribe({
      next: cs => { this.corrections.set(cs.map(c => ({ ...c, selected: true }))); this.checking.set(false); },
      error: e => { this.error.set(errorMessage(e)); this.checking.set(false); }
    });
  }

  applyCorrections() {
    const picks = (this.corrections() ?? []).filter(c => c.selected).sort((a, b) => b.offset - a.offset);
    let applied = 0;
    for (const c of picks) {
      const keys = c.path.split('.');
      let obj: any = this.r;
      for (const k of keys.slice(0, -1)) obj = obj?.[k];
      const last = keys[keys.length - 1];
      const text: string | undefined = obj?.[last];
      if (typeof text !== 'string' || text.substr(c.offset, c.length) !== c.original) continue;
      obj[last] = text.slice(0, c.offset) + c.replacement + text.slice(c.offset + c.length);
      applied++;
    }
    this.corrections.set(null);
    this.info.set(`Applied ${applied} correction(s).`);
    this.save();
  }

  where(path: string) {
    const p = path.split('.');
    if (p[0] === 'experience') return `${this.r.experience[+p[1]]?.role || 'Role ' + (+p[1] + 1)}, bullet ${+p[3] + 1}`;
    if (p[0] === 'projects') return this.r.projects[+p[1]]?.name || 'Project ' + (+p[1] + 1);
    if (p[0] === 'awards') return this.r.awards[+p[1]]?.title || 'Award ' + (+p[1] + 1);
    if (p[0] === 'customSections') {
      const c = this.r.customSections[+p[1]];
      return `${c?.title || 'Section'}: ${c?.items[+p[3]]?.title || 'entry ' + (+p[3] + 1)}`;
    }
    if (p[0] === 'certifications') return `Certification ${+p[1] + 1}`;
    return p[0][0].toUpperCase() + p[0].slice(1);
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
