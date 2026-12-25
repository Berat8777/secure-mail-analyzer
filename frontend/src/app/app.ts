import { Component, inject, ChangeDetectorRef, OnInit } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { CommonModule } from '@angular/common';

const API_URL = 'http://localhost:8080/api';
// Oturum çerezinin backend'e gönderilmesi için gerekli
const WITH_SESSION = { withCredentials: true };

interface CurrentUser {
  email: string;
  username: string;
  role: string;
}

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [FormsModule, CommonModule],
  templateUrl: './app.html',
  styleUrls: ['./app.css']
})
export class AppComponent implements OnInit {
  stats: any = null;
  private readonly http = inject(HttpClient);
  private readonly cdr = inject(ChangeDetectorRef);

  // Analiz türlerine ADMIN eklendi
  analysisType: 'EMAIL' | 'URL' | 'HISTORY' | 'ADMIN' = 'EMAIL';
  emailContent = '';

  // Oturum bilgileri
  currentUser: CurrentUser | null = null;
  sessionChecked = false;
  authMode: 'LOGIN' | 'REGISTER' = 'LOGIN';
  email = '';
  username = '';
  password = '';

  analysisResult: any = null;
  isLoading = false;
  errorMessage = '';
  
  // Geçmiş verileri tutacak liste
  historyList: any[] = []; 

  ngOnInit(): void {
    // Sayfa yenilendiğinde açık oturum varsa devam et
    this.http.get<CurrentUser>(`${API_URL}/auth/me`, WITH_SESSION).subscribe({
      next: (user) => {
        this.currentUser = user;
        this.sessionChecked = true;
        this.cdr.detectChanges();
      },
      error: () => {
        this.sessionChecked = true;
        this.cdr.detectChanges();
      }
    });
  }

  get isAdmin(): boolean {
    return this.currentUser?.role === 'ADMIN';
  }

  toggleAuthMode(): void {
    this.authMode = this.authMode === 'LOGIN' ? 'REGISTER' : 'LOGIN';
    this.errorMessage = '';
  }

  submitAuth(): void {
    const email = this.email.trim();
    const username = this.username.trim();

    if (!email || !this.password || (this.authMode === 'REGISTER' && !username)) {
      this.errorMessage = 'Lütfen tüm alanları doldurun.';
      return;
    }

    this.isLoading = true;
    this.errorMessage = '';

    if (this.authMode === 'LOGIN') {
      this.login(email);
      return;
    }

    this.http.post(`${API_URL}/users/register`, { email, username, password: this.password }, WITH_SESSION)
      .subscribe({
        next: () => this.login(email),
        error: (error) => this.handleError(error, 'Hesap oluşturulamadı.')
      });
  }

  private login(email: string): void {
    this.http.post<CurrentUser>(`${API_URL}/auth/login`, { email, password: this.password }, WITH_SESSION)
      .subscribe({
        next: (user) => {
          this.resetSession();
          this.currentUser = user;
          this.cdr.detectChanges();
        },
        error: (error) => this.handleError(error, 'Giriş yapılamadı.')
      });
  }

  logout(): void {
    this.http.post(`${API_URL}/auth/logout`, null, WITH_SESSION).subscribe({
      next: () => {
        this.resetSession();
        this.cdr.detectChanges();
      },
      error: (error) => this.handleError(error, 'Çıkış yapılamadı.')
    });
  }

  // Önceki kullanıcının verileri ekranda kalmasın
  private resetSession(): void {
    this.currentUser = null;
    this.authMode = 'LOGIN';
    this.username = '';
    this.password = '';
    this.historyList = [];
    this.stats = null;
    this.isLoading = false;
    this.setAnalysisType('EMAIL');
  }

  private handleError(error: HttpErrorResponse, fallback: string): void {
    this.isLoading = false;
    if (error.status === 401 && this.currentUser) {
      this.resetSession();
      this.errorMessage = 'Oturumunuz sona erdi, lütfen tekrar giriş yapın.';
    } else {
      this.errorMessage = typeof error.error === 'string' && error.error ? error.error : fallback;
    }
    this.cdr.detectChanges();
  }

  setAnalysisType(type: 'EMAIL' | 'URL' | 'HISTORY' | 'ADMIN') {
    this.analysisType = type;
    this.emailContent = ''; 
    this.analysisResult = null;
    this.errorMessage = '';

    if (type === 'ADMIN') { 
      this.fetchStats(); 
    }
    
    // Geçmiş sekmesine geçilirse, veritabanından geçmişi çek
    if (type === 'HISTORY') {
      this.fetchHistory();
    }
  }

  fetchStats(): void {
    this.isLoading = true;
    this.http.get<any>(`${API_URL}/analysis/stats`, WITH_SESSION).subscribe({
      next: (data) => {
        this.stats = data;
        this.isLoading = false;
        this.cdr.detectChanges();
      },
      error: (error) => this.handleError(error, 'İstatistikler yüklenemedi.')
    });
  }

  fetchHistory(): void {
    this.isLoading = true;
    this.http.get<any[]>(`${API_URL}/analysis/history`, WITH_SESSION)
      .subscribe({
        next: (data) => {
          this.historyList = data;
          this.isLoading = false;
          this.cdr.detectChanges();
        },
        error: (error) => this.handleError(error, 'Geçmiş analizler yüklenirken bir hata oluştu.')
      });
  }

  analyzeContent(): void {
    const content = this.emailContent.trim();

    if (!content) {
      this.errorMessage = this.analysisType === 'EMAIL' 
        ? 'Analiz metni boş bırakılamaz.' 
        : 'URL boş bırakılamaz.';
      return;
    }

    this.isLoading = true;
    this.errorMessage = '';
    this.analysisResult = null;
    this.cdr.detectChanges();

    this.http.post<any>(`${API_URL}/analysis/save`, {
      contentType: this.analysisType,
      content
    }, WITH_SESSION).subscribe({
      next: (response) => {
        this.isLoading = false; 

        try {
          let riskLevel = response?.riskLevel ?? 'BILINMIYOR';
          let reasons = response?.riskReasons ?? [];

          if (typeof reasons === 'string') {
            try {
              reasons = JSON.parse(reasons);
            } catch (e) {
              reasons = [reasons];
            }
          }

          if (!Array.isArray(reasons)) {
            reasons = reasons ? [reasons] : [];
          }

          reasons = reasons.map((r: any) => {
            if (typeof r === 'object' && r !== null) {
              return r.description || r.text || r.reason || JSON.stringify(r);
            }
            return r;
          });

          this.analysisResult = {
            riskLevel: riskLevel,
            riskReasons: reasons
          };
        } catch (parseError) {
          this.errorMessage = "Sunucudan gelen veri işlenirken hata oluştu.";
        }

        this.cdr.detectChanges();
      },
      error: (error) => this.handleError(error, 'Analiz sırasında bir hata oluştu.')
    });
  }
}