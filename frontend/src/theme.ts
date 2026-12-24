import { createTheme, Button, Card, Drawer, Modal, Table, type MantineColorsTuple } from '@mantine/core';

const iris: MantineColorsTuple = [
  '#f1efff', '#e0dcff', '#c4bcff', '#a99dff', '#9486fb', '#8272f4', '#7562ea', '#6450d4', '#5643b8', '#46369a',
];
const night: MantineColorsTuple = [
  '#eceefa', '#c3c7dd', '#9298b5', '#666c8a', '#33384f', '#252a3f', '#171b2c', '#0f1220', '#0a0c17', '#06070f',
];
const heading = "'Sora Variable', 'Geist Variable', system-ui, sans-serif";

export const theme = createTheme({
  primaryColor: 'iris',
  primaryShade: 5,
  colors: { iris, dark: night },
  fontFamily: "'Geist Variable', system-ui, sans-serif",
  headings: { fontFamily: heading, fontWeight: '600' },
  defaultRadius: 'md',
  cursorType: 'pointer',
  components: {
    Card: Card.extend({ defaultProps: { radius: 20, padding: 'lg' }, classNames: { root: 'glass' } }),
    Table: Table.extend({ defaultProps: { verticalSpacing: 'md', horizontalSpacing: 'md' } }),
    Modal: Modal.extend({ defaultProps: { centered: true, radius: 20, overlayProps: { backgroundOpacity: 0.6, blur: 8 } }, classNames: { content: 'sheet', header: 'sheet-head' } }),
    Drawer: Drawer.extend({ defaultProps: { position: 'right', size: 'lg', offset: 10, radius: 20, overlayProps: { backgroundOpacity: 0.55, blur: 6 } }, classNames: { content: 'sheet', header: 'sheet-head' } }),
    Button: Button.extend({ defaultProps: { radius: 'xl' }, classNames: { root: 'btn' } }),
  },
});
