import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { environment } from '../../environments/environment';
import { AtsReport, Correction, ParseResponse, Resume, TailorResponse } from './models';

@Injectable({ providedIn: 'root' })
export class ApiService {
  private http = inject(HttpClient);
  private base = environment.apiUrl;

  info() {
    return this.http.get<{ aiEnabled: boolean; version: string }>(`${this.base}/info`);
  }

  score(body: { resumeText?: string; resume?: Resume; jobDescription: string }) {
    return this.http.post<AtsReport>(`${this.base}/ats/score`, body);
  }

  scoreFile(file: File, jobDescription: string) {
    const fd = new FormData();
    fd.append('file', file);
    fd.append('jobDescription', jobDescription ?? '');
    return this.http.post<AtsReport>(`${this.base}/ats/score-file`, fd);
  }

  tailor(body: { resumeText?: string; resume?: Resume; jobDescription: string; confirmedSkills: string[]; targetTitle?: string }) {
    return this.http.post<TailorResponse>(`${this.base}/ats/tailor`, body);
  }

  parseFile(file: File) {
    const fd = new FormData();
    fd.append('file', file);
    return this.http.post<ParseResponse>(`${this.base}/resume/parse`, fd);
  }

  parseText(text: string) {
    return this.http.post<ParseResponse>(`${this.base}/resume/parse-text`, { text });
  }

  proofread(resume: Resume) {
    return this.http.post<Correction[]>(`${this.base}/resume/proofread`, resume);
  }

  download(resume: Resume, format: 'pdf' | 'docx'): Observable<void> {
    return this.http.post(`${this.base}/resume/export/${format}`, resume, { responseType: 'blob', observe: 'response' }).pipe(
      map(res => {
        const cd = res.headers.get('Content-Disposition') ?? '';
        const name = /filename="?([^"]+)"?/.exec(cd)?.[1] ?? `Resume.${format}`;
        const url = URL.createObjectURL(res.body!);
        const a = document.createElement('a');
        a.href = url;
        a.download = name;
        a.click();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
      })
    );
  }
}

export function errorMessage(err: any): string {
  return err?.error?.message || err?.error?.detail || err?.message || 'Something went wrong';
}
