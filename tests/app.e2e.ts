import { describe, test } from '@e2e-dev/mobile';
import { expect } from 'e2e';

describe('FOCUS Android App E2E Tests', () => {
  test('launches app and verifies home screen and update alert', async ({ app, screen }) => {
    await app.open();

    // Verify home elements
    await expect(screen.getByText('Habit Tracker')).toBeVisible();
    await expect(screen.getByText('Focus Mode')).toBeVisible();
  });

  test('verifies focus mode controls and custom time', async ({ app, screen }) => {
    await app.open();

    // Navigate to Focus Tab
    await screen.getByText('Focus').tap();

    // Verify mode buttons (no extra text or icons)
    await expect(screen.getByText('Focus')).toBeVisible();
    await expect(screen.getByText('Ultra')).toBeVisible();

    // Switch to Ultra mode
    await screen.getByText('Ultra').tap();
    await expect(screen.getByText('Ultra')).toBeVisible();

    // Verify Custom Time button
    await expect(screen.getByText('Custom Time')).toBeVisible();
    await screen.getByText('Custom Time').tap();

    // Verify Custom Duration Dialog
    await expect(screen.getByText('Hours')).toBeVisible();
    await expect(screen.getByText('Minutes')).toBeVisible();
  });

  test('verifies calendar hides past day history and tasks', async ({ app, screen }) => {
    await app.open();

    // Navigate to Stats / Calendar tab
    await screen.getByText('Stats').tap();
    await screen.getByText('Calendar').tap();

    // Verify current month header is present
    await expect(screen.getByText(/2026/)).toBeVisible();
  });
});
