import { AfterViewInit, Component, ElementRef, OnDestroy, computed, input, signal, viewChild } from '@angular/core';
import { Award, DEFAULT_ORDER, Resume, SECTION_LABELS, SkillGroup, defaultLayout } from '../core/models';

const PAGE_W = 816;
const PAGE_H = 1056;

@Component({
  selector: 'app-resume-preview',
  template: `
    @let r = resume();
    @let l = layout();
    <div class="stage" #stage>
      <div class="page-info">
        ≈ {{ pages() }} page{{ pages() > 1 ? 's' : '' }}
        @if (lastPageFill() < 0.2 && pages() > 1) { <span class="warn-text inline">- last page is almost empty; try the Compact preset</span> }
      </div>
      <div class="scaler" [style.height.px]="height() * scale()">
        <div class="paper" #paper
             [style.transform]="'scale(' + scale() + ')'"
             [style.padding.px]="l.margin * 96"
             [style.font-family]="l.fontFamily + ', Helvetica, Arial, sans-serif'"
             [style.font-size.pt]="l.fontSize"
             [style.line-height]="l.lineHeight"
             [style.--para]="l.paragraphSpacing + 'pt'"
             [style.--section]="l.sectionSpacing + 'pt'">
          @for (n of breaks(); track n) { <div class="page-break" [style.top.px]="n * PAGE_H"><span>Page {{ n + 1 }}</span></div> }

          <div [style.text-align]="l.headerAlign">
            <h1>{{ r.fullName || 'Your Name' }}</h1>
            @if (r.title) { <div class="p-title">{{ r.title }}</div> }
            <div class="p-contact">{{ join([r.email, r.phone, r.location, r.linkedin, r.website], ' | ') }}</div>
          </div>

          @for (s of order(); track s) {
            @if (has(s)) {
              <h2>{{ heading(s) }}</h2>
              <div [style.text-align]="l.bodyAlign">
                @switch (s) {
                  @case ('summary') { <p class="para">{{ r.summary }}</p> }
                  @case ('skills') {
                    @for (g of groups(); track $index; let i = $index) {
                      @if (l.skillsStyle === 'stacked' && g.category.trim()) {
                        <p class="skill-head" [style.margin-top.pt]="i ? l.skillSpaceAbove : 0" [style.margin-bottom.pt]="l.skillSpaceBelow"><b>{{ g.category }}</b></p>
                        <p class="skill-items">{{ items(g) }}</p>
                      } @else {
                        <p class="skill-items" [style.margin-top.pt]="i ? l.skillSpaceAbove : 0" [style.margin-bottom.pt]="l.skillSpaceBelow">
                          @if (g.category.trim()) { <b>{{ g.category }}: </b> }{{ items(g) }}
                        </p>
                      }
                    }
                  }
                  @case ('experience') {
                    @for (e of r.experience; track $index) {
                      @if (e.role || e.company) {
                        <div class="p-row"><b>{{ join([e.role, e.company], ', ') }}</b><b>{{ dates(e.startDate, e.endDate) }}</b></div>
                        @if (e.location) { <div class="p-sub">{{ e.location }}</div> }
                        <ul>@for (b of e.bullets; track $index) { @if (b.trim()) { <li>{{ b }}</li> } }</ul>
                      }
                    }
                  }
                  @case ('projects') {
                    @for (p of r.projects; track $index) {
                      @if (p.name) {
                        <div class="p-row"><b>{{ p.name }}</b><b>{{ p.date }}</b></div>
                        @if (p.description.trim()) { <p class="para">{{ p.description }}</p> }
                      }
                    }
                  }
                  @case ('education') {
                    @for (e of r.education; track $index) {
                      @if (e.degree || e.institution) {
                        <div class="p-row"><b>{{ join([e.degree, e.institution], ', ') }}</b><b>{{ dates(e.startDate, e.endDate) }}</b></div>
                        @if (e.location || e.grade) { <div class="p-sub">{{ join([e.location, e.grade], ' | ') }}</div> }
                      }
                    }
                  }
                  @case ('certifications') {
                    <ul>@for (c of r.certifications; track $index) { @if (c.trim()) { <li>{{ c }}</li> } }</ul>
                  }
                  @default {
                    @for (a of entries(s); track $index) {
                      @if (a.title.trim() || a.description.trim()) {
                        <div class="p-row"><b>{{ join([a.title, a.organization], ', ') }}</b><b>{{ a.date }}</b></div>
                        @if (a.description.trim()) { <p class="para">{{ a.description }}</p> }
                      }
                    }
                  }
                }
              </div>
            }
          }
        </div>
      </div>
    </div>
  `
})
export class ResumePreviewComponent implements AfterViewInit, OnDestroy {
  resume = input.required<Resume>();
  readonly PAGE_H = PAGE_H;
  labels = SECTION_LABELS;
  stage = viewChild.required<ElementRef<HTMLElement>>('stage');
  paper = viewChild.required<ElementRef<HTMLElement>>('paper');
  scale = signal(1);
  height = signal(PAGE_H);
  private ro?: ResizeObserver;

  layout = computed(() => ({ ...defaultLayout(), ...(this.resume().layout ?? {}) }));
  order = computed(() => {
    const r = this.resume();
    return [...new Set([...(r.sectionOrder ?? []), ...DEFAULT_ORDER, ...(r.customSections ?? []).map(c => 'custom-' + c.id)])];
  });

  private custom(s: string) {
    return (this.resume().customSections ?? []).find(c => 'custom-' + c.id === s);
  }

  heading(s: string) {
    return (this.labels as Record<string, string>)[s] ?? (this.custom(s)?.title ?? '').toUpperCase();
  }

  entries(s: string): Award[] {
    return s === 'awards' ? this.resume().awards ?? [] : this.custom(s)?.items ?? [];
  }
  groups = computed<SkillGroup[]>(() => {
    const r = this.resume();
    const g = (r.skillGroups ?? []).filter(x => x.items.some(i => i.trim()));
    return g.length ? g : r.skills?.length ? [{ category: '', items: r.skills }] : [];
  });
  pages = computed(() => Math.max(1, Math.ceil((this.height() - 2) / PAGE_H)));
  breaks = computed(() => Array.from({ length: this.pages() - 1 }, (_, i) => i + 1));
  lastPageFill = computed(() => {
    const rest = this.height() - (this.pages() - 1) * PAGE_H;
    return rest / PAGE_H;
  });

  ngAfterViewInit() {
    this.ro = new ResizeObserver(() => {
      const w = this.stage().nativeElement.clientWidth;
      this.scale.set(Math.min(1, w / PAGE_W));
      this.height.set(Math.max(PAGE_H, this.paper().nativeElement.offsetHeight));
    });
    this.ro.observe(this.stage().nativeElement);
    this.ro.observe(this.paper().nativeElement);
  }

  ngOnDestroy() {
    this.ro?.disconnect();
  }

  has(s: string) {
    const r = this.resume();
    switch (s) {
      case 'summary': return !!r.summary?.trim();
      case 'skills': return this.groups().length > 0;
      case 'experience': return r.experience.some(e => e.role?.trim() || e.company?.trim());
      case 'projects': return r.projects.some(p => p.name?.trim());
      case 'education': return r.education.some(e => e.degree?.trim() || e.institution?.trim());
      case 'certifications': return r.certifications.some(c => c.trim());
    }
    return !!this.heading(s).trim() && this.entries(s).some(a => a.title?.trim() || a.description?.trim());
  }

  items(g: SkillGroup) {
    return g.items.map(i => i.trim()).filter(Boolean).join(', ');
  }

  join(parts: (string | undefined)[], sep: string) {
    return parts.filter(p => p && p.trim()).join(sep);
  }

  dates(s: string, e: string) {
    if (!s && !e) return '';
    if (!s) return e;
    return `${s} - ${e || 'Present'}`;
  }
}
