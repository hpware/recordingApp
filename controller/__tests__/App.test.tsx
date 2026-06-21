import React from 'react';
import { render } from '@testing-library/react-native';
import App from '../src/App';

describe('App', () => {
  it('renders without crashing', () => {
    const { getByText } = render(<App />);
    expect(getByText('Connect')).toBeTruthy();
    expect(getByText('Control')).toBeTruthy();
    expect(getByText('Settings')).toBeTruthy();
  });
});
