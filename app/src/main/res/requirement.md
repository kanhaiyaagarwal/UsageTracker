Requirements (Keep Simple)
1. Today's Usage (Bold/Colored)

Show today's usage in bold, larger text
Color-coded based on usage time:

Green: 0-1 hour
Yellow: 1-3 hours
Red: 3+ hours



2. Usage Statistics

Highest usage in last 2 weeks (date + time)
Lowest usage in last 2 weeks (date + time)

3. Simple Timeline View

Mini bar chart for each app showing last 7 days
Small bars under each app name
Just visual representation, no complex charts

Desired Layout
┌──────────────────────────────┐
│ Instagram: 2h 30m (RED)      │
│ ▓▓▓▓▓░░ (7-day bars)         │
│ High: Dec 15 (3h) Low: Dec 8 (20m) │
├──────────────────────────────┤
│ Chrome: 1h 15m (YELLOW)      │  
│ ▓▓▓░░░░ (7-day bars)         │
│ High: Dec 12 (2h) Low: Dec 6 (30m) │
├──────────────────────────────┤
│ Netflix: 45m (GREEN)         │
│ ▓▓░░░░░ (7-day bars)         │
│ High: Dec 14 (2h) Low: Dec 5 (0m)  │
└──────────────────────────────┘
What I Need

Enhanced UsageStatsHelper.kt - Store 14 days of data, calculate min/max
Updated widget_layout.xml - Visual layout with colors and mini charts
Modified AppWidgetProvider.kt - Apply colors and display statistics
Simple bar chart view - Custom view for timeline bars

Color Scheme

Green: #4CAF50 (low usage)
Yellow: #FF9800 (medium usage)
Red: #F44336 (high usage)
Background: #CC000000 (dark transparent)

Keep it simple - just these 4 features, no complex analytics or animations.
