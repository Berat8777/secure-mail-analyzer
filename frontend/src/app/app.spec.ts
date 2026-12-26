import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { AppComponent } from './app';

const API = '/api';

describe('AppComponent', () => {
  let fixture: ComponentFixture<AppComponent>;
  let http: HttpTestingController;
  let page: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AppComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AppComponent);
    page = fixture.nativeElement;
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  function startWithoutSession() {
    http.expectOne(`${API}/auth/me`).flush(null, { status: 401, statusText: 'Unauthorized' });
  }

  function startAs(role: string) {
    http.expectOne(`${API}/auth/me`).flush({ email: 'a@example.com', username: 'A', role });
  }

  it('should render title', () => {
    startWithoutSession();
    expect(page.querySelector('h1')?.textContent).toContain('Yapay Zeka Destekli Güvenlik Analizi');
  });

  it('shows only the login form without a session', () => {
    startWithoutSession();
    expect(page.querySelector('.auth-form')).toBeTruthy();
    expect(page.querySelector('.tabs')).toBeNull();
  });

  it('logs in and opens the app', () => {
    startWithoutSession();
    const app = fixture.componentInstance;
    app.email = ' a@example.com ';
    app.password = 'secret';
    app.submitAuth();

    const request = http.expectOne(`${API}/auth/login`);
    expect(request.request.body).toEqual({ email: 'a@example.com', password: 'secret' });
    request.flush({ email: 'a@example.com', username: 'A', role: 'USER' });

    expect(page.querySelector('.auth-form')).toBeNull();
    expect(page.querySelector('.tabs')).toBeTruthy();
    expect(app.password).toBe('');
  });

  it('shows the server message when login fails', () => {
    startWithoutSession();
    const app = fixture.componentInstance;
    app.email = 'a@example.com';
    app.password = 'wrong';
    app.submitAuth();
    http.expectOne(`${API}/auth/login`).flush('hatalı', { status: 401, statusText: 'Unauthorized' });
    expect(page.querySelector('.error-box')?.textContent).toContain('hatalı');
  });

  it('hides the admin tab from normal users', () => {
    startAs('USER');
    expect(page.querySelector('.tabs')?.textContent).not.toContain('Admin Dashboard');
  });

  it('shows the admin tab to admins', () => {
    startAs('ADMIN');
    expect(page.querySelector('.tabs')?.textContent).toContain('Admin Dashboard');
  });

  it('returns to the login form when the session has expired', () => {
    startAs('USER');
    fixture.componentInstance.setAnalysisType('HISTORY');
    http.expectOne(`${API}/analysis/history`).flush(null, { status: 401, statusText: 'Unauthorized' });
    expect(page.querySelector('.auth-form')).toBeTruthy();
    expect(page.querySelector('.error-box')?.textContent).toContain('Oturumunuz sona erdi');
  });

  function analyze(source: 'AI' | 'RULES') {
    startAs('USER');
    fixture.componentInstance.emailContent = 'metin';
    fixture.componentInstance.analyzeContent();
    http.expectOne(`${API}/analysis/save`).flush({ riskLevel: 'HIGH', riskReasons: ['neden'], source });
  }

  it('says so when the result comes from the rules only', () => {
    analyze('RULES');
    expect(page.querySelector('.rules-notice')).toBeTruthy();
  });

  it('shows no notice for an AI result', () => {
    analyze('AI');
    expect(page.querySelector('.result-section')?.textContent).toContain('neden');
    expect(page.querySelector('.rules-notice')).toBeNull();
  });
});
