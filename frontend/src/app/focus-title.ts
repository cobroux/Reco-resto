/** Moves the focus to the title of the screen (or its main area), so screen readers announce what changed. */
export function focusTitle(root: ParentNode): void {
  const target = root.querySelector<HTMLElement>('h1') ?? root.querySelector<HTMLElement>('main');
  target?.setAttribute('tabindex', '-1');
  target?.focus();
}
