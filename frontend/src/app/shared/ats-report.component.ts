import { Component, computed, input } from '@angular/core';
import { AtsReport } from '../core/models';

@Component({
  selector: 'app-ats-report',
  template: `
    @let r = report();
    <div class="report">
      <div class="score-head">
        <div class="gauge" [style.--val]="r.overallScore" [class]="'gauge ' + level()">
          <span>{{ r.overallScore }}</span><small>/100</small>
        </div>
        <div>
          <h3>{{ label() || 'ATS Score' }}</h3>
          <p class="verdict">{{ r.verdict }}</p>
          @if (r.detectedJobTitle) { <p class="muted">Target role detected: <b>{{ r.detectedJobTitle }}</b></p> }
          <p class="muted">{{ r.wordCount }} words</p>
        </div>
      </div>

      <div class="breakdown">
        @for (b of breakdown(); track b.key) {
          <div class="bar-row">
            <span>{{ b.key }}</span>
            <div class="bar"><div [style.width.%]="b.value" [class]="'fill ' + lvl(b.value)"></div></div>
            <b>{{ b.value }}</b>
          </div>
        }
      </div>

      @if (!compact()) {
        @if (r.matchedSkills.length || r.missingSkills.length) {
          <div class="chips-block">
            <h4>Hard skills</h4>
            @for (s of r.matchedSkills; track s) { <span class="chip ok">✓ {{ s }}</span> }
            @for (s of r.missingSkills; track s) { <span class="chip miss">✗ {{ s }}</span> }
          </div>
        }
        @if (r.matchedKeywords.length || r.missingKeywords.length) {
          <div class="chips-block">
            <h4>Job description keywords</h4>
            @for (s of r.matchedKeywords; track s) { <span class="chip ok">✓ {{ s }}</span> }
            @for (s of r.missingKeywords; track s) { <span class="chip miss">✗ {{ s }}</span> }
          </div>
        }
        <h4>Recommendations</h4>
        <ul class="suggestions">
          @for (s of r.suggestions; track $index) {
            <li [class]="s.severity"><span class="tag">{{ s.category }}</span>{{ s.message }}</li>
          }
        </ul>
      }
    </div>
  `
})
export class AtsReportComponent {
  report = input.required<AtsReport>();
  label = input<string>('');
  compact = input(false);

  breakdown = computed(() => Object.entries(this.report().breakdown).map(([key, value]) => ({ key, value })));
  level = computed(() => this.lvl(this.report().overallScore));

  lvl(v: number) {
    return v >= 80 ? 'good' : v >= 60 ? 'ok' : 'bad';
  }
}
