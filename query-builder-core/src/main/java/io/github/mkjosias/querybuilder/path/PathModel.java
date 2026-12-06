package io.github.mkjosias.querybuilder.path;

public interface PathModel {

    Class<?> type();

    ResolvedPath resolve(String dotPath);

    PathModel at(ResolvedPath relation);
}
