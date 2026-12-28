import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-home',
  imports: [RouterLink],
  template: `
    <section class="hero">
      <h1>Beat the ATS. Land the interview.</h1>
      <p>Score your resume against any job description, tailor it in one click, or build an enterprise-ready, ATS-friendly resume from scratch.</p>
    </section>
    <div class="cards">
      <a routerLink="/score" class="card">
        <div class="icon">📊</div>
        <h3>ATS Score Checker</h3>
        <p>Upload your resume and paste a job description to get a match score, missing skills and keyword gaps.</p>
      </a>
      <a routerLink="/tailor" class="card">
        <div class="icon">🎯</div>
        <h3>Tailor Resume</h3>
        <p>Automatically align your headline, summary, skills and bullet points to a specific job - without inventing facts.</p>
      </a>
      <a routerLink="/builder" class="card">
        <div class="icon">🛠️</div>
        <h3>Resume Builder</h3>
        <p>Build a clean single-column resume that parses correctly in Workday, Taleo, iCIMS, Greenhouse, Lever and SuccessFactors.</p>
      </a>
    </div>
    <section class="panel rules">
      <h2>What enterprise ATS platforms expect</h2>
      <ul>
        <li>Single-column layout - no tables, text boxes, columns, images, icons or graphics.</li>
        <li>Standard section headings: Professional Summary, Skills, Professional Experience, Education, Certifications.</li>
        <li>Standard fonts (Calibri, Arial, Helvetica) at 10-12pt, contact details in the body (not in headers/footers).</li>
        <li>Consistent dates (e.g. "Mar 2021 - Present") and job title, company on every role.</li>
        <li>Exact keywords from the job description, used naturally in Skills and in experience bullets.</li>
        <li>Bullets that start with an action verb and include measurable impact (%, $, time, scale).</li>
        <li>Submit as .docx or text-based PDF (not a scanned image).</li>
      </ul>
    </section>
  `
})
export class HomeComponent {}
