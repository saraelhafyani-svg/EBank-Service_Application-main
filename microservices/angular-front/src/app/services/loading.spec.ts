import { LoadingService } from './loading';

describe('LoadingService', () => {
  it('stays active until every request has finished', () => {
    const service = new LoadingService();
    expect(service.isLoading()).toBe(false);
    service.start();
    service.start();
    service.stop();
    expect(service.isLoading()).toBe(true);
    service.stop();
    expect(service.isLoading()).toBe(false);
  });

  it('never goes below zero', () => {
    const service = new LoadingService();
    service.stop();
    service.start();
    expect(service.isLoading()).toBe(true);
  });
});
