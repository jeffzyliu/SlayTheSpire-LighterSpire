package lighterspire;

import javassist.ClassPool;

/** Loads the classes as they are in the pool, with the patches. */
final class Changed extends ClassLoader {
    private final ClassPool pool;

    Changed(ClassPool pool) {
        super(Changed.class.getClassLoader().getParent());
        this.pool = pool;
    }

    @Override protected Class<?> findClass(String name) throws ClassNotFoundException {
        try {
            byte[] code = pool.get(name).toBytecode();
            return defineClass(name, code, 0, code.length);
        } catch (Exception e) {
            throw new ClassNotFoundException(name, e);
        }
    }
}
