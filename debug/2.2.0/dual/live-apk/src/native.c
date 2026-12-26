// Python executes on a dedicated thread in a dedicated Android process.
// Use only the engine resources packaged with this APK.
extern void Py_InitializeEx(int signals);
extern int Py_IsInitialized(void);
extern int PyRun_SimpleString(const char *);
extern int setenv(const char*,const char*,int);
extern char *getenv(const char*);
extern int chdir(const char*);
#define EXPORT __attribute__((visibility("default")))
EXPORT int Java_io_spirebox_mobile_EngineService_runNative(void *env, void *obj) {
    const char *p=getenv("SB_ROOT");
    if (!p||!p[0]||chdir(p)!=0) return -3;
    setenv("PYTHONHOME",p,1);
    setenv("PYTHONDONTWRITEBYTECODE","1",1);
    setenv("PYTHONNOUSERSITE","1",1);
    setenv("PYTHONUNBUFFERED","1",1);
    setenv("PYTHONUTF8","1",1);
    setenv("KMP_AFFINITY","disabled",1);
    setenv("KMP_TOPOLOGY_METHOD","flat",1);
    setenv("OPENBLAS_NUM_THREADS","1",1);
    setenv("OMP_NUM_THREADS","2",1);
    if (Py_IsInitialized()) return -4;
    Py_InitializeEx(0);
    if (!Py_IsInitialized())return -2;
    return PyRun_SimpleString("import os,sys\nsys.path.insert(0, os.environ['SB_ROOT'])\nimport sb_engine\nsb_engine.run()\n");
}
#ifdef SMOKE
int main(void) {return Java_io_spirebox_mobile_EngineService_runNative(0,0);}
#endif
