<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="title" value="Log in"/>
<%@ include file="../includes/header.jsp" %>
<div class="row justify-content-center">
    <div class="col-md-5">
        <h1 class="h3 mb-3">Log in</h1>
        <form method="post" action="${pageContext.request.contextPath}/login" class="card card-body">
            <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
            <div class="mb-3">
                <label for="email" class="form-label">Email</label>
                <input type="email" class="form-control" id="email" name="email" value="<c:out value='${email}'/>" required autofocus>
            </div>
            <div class="mb-3">
                <label for="password" class="form-label">Password</label>
                <input type="password" class="form-control" id="password" name="password" required>
            </div>
            <button type="submit" class="btn btn-primary">Log in</button>
        </form>
        <p class="mt-3">No account yet? <a href="${pageContext.request.contextPath}/register">Register</a></p>
    </div>
</div>
<%@ include file="../includes/footer.jsp" %>
