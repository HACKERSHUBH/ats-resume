import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <header class="nav">
      <a routerLink="/" class="brand">ATS<span>Resume</span>Pro</a>
      <nav>
        <a routerLink="/score" routerLinkActive="active">ATS Score</a>
        <a routerLink="/tailor" routerLinkActive="active">Tailor</a>
        <a routerLink="/builder" routerLinkActive="active">Builder</a>
      </nav>
    </header>
    <main class="container"><router-outlet /></main>
    <footer class="footer">Your resume is processed in memory and never stored on the server.</footer>
  `
})
export class App {}
