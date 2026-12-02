import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { App } from './app';

@Component({ template: '<main><h1>Un</h1></main>' })
class First {}
@Component({ template: '<main><h1>Deux</h1></main>' })
class Second {}

describe('App', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [
        provideRouter([
          { path: 'first', component: First },
          { path: 'second', component: Second },
        ]),
      ],
    }).compileComponents();
  });

  it('should create the app', () => {
    const fixture = TestBed.createComponent(App);
    expect(fixture.componentInstance).toBeTruthy();
  });

  it('should only host a router outlet, without placeholder content', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('router-outlet')).not.toBeNull();
    expect(compiled.querySelector('h1')).toBeNull();
    expect(compiled.textContent?.trim()).toBe('');
  });

  it('focuses the title of the new screen, not on the first load (WCAG 2.4.3)', async () => {
    const fixture = TestBed.createComponent(App);
    const root = fixture.nativeElement as HTMLElement;
    document.body.appendChild(root);
    const router = TestBed.inject(Router);

    await router.navigateByUrl('/first');
    await fixture.whenStable();
    expect(document.activeElement).toBe(document.body);

    await router.navigateByUrl('/second');
    await fixture.whenStable();
    expect(document.activeElement).toBe(root.querySelector('h1'));
    root.remove();
  });
});
