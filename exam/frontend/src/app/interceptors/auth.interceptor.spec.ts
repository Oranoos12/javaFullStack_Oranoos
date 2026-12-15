import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthService } from '../services/auth.service';
import { authInterceptor } from './auth.interceptor';
 
describe('authInterceptor', () => {
  let httpMock: HttpTestingController;
 
  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([authInterceptor])), provideHttpClientTesting()]
    });
    httpMock = TestBed.inject(HttpTestingController);
  });
 
  afterEach(() => {
    httpMock.verify();
  });
 
  it('should add user and role headers when logged in', () => {
    TestBed.inject(AuthService).login('jan', 'KLANT');
 
    TestBed.inject(HttpClient).get('/test').subscribe();
 
    const request = httpMock.expectOne('/test');
    expect(request.request.headers.get('X-User-Id')).toBe('jan');
    expect(request.request.headers.get('X-User-Role')).toBe('KLANT');
    request.flush({});
  });
 
  it('should not add headers when nobody is logged in', () => {
    TestBed.inject(HttpClient).get('/test').subscribe();
 
    const request = httpMock.expectOne('/test');
    expect(request.request.headers.has('X-User-Id')).toBe(false);
    expect(request.request.headers.has('X-User-Role')).toBe(false);
    request.flush({});
  });
});