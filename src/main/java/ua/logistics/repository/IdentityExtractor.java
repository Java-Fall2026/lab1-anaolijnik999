package ua.logistics.repository;

@FunctionalInterface
public interface IdentityExtractor<T> {
    String extract(T item);
}