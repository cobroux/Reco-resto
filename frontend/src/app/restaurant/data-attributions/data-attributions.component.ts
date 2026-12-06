import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { DataProvider } from '../../search/search-result';

/** Mention of the data providers, linked (spec 009, FR-013: ODbL). Colour and size come from the host. */
@Component({
  selector: 'app-data-attributions',
  template: `
    @if (providers()?.length) {
      <span class="providers" data-testid="data-providers">
        @for (item of providers(); track $index) {
          @if (item.providerUri) {
            <a [href]="item.providerUri" target="_blank" rel="noopener noreferrer">{{
              item.provider
            }}</a>
          } @else {
            <span>{{ item.provider }}</span>
          }
        }
      </span>
    }
  `,
  styles: `
    :host {
      display: flex;
    }

    .providers {
      display: flex;
      flex-wrap: wrap;
      justify-content: inherit;
      gap: 0 6px;
    }

    a {
      display: inline-flex;
      align-items: center;
      min-height: 24px; /* WCAG 2.5.8 target size */
      color: inherit;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DataAttributionsComponent {
  readonly providers = input<readonly DataProvider[]>();
}
